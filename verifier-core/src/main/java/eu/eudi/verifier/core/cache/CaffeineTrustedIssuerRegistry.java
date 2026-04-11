package eu.eudi.verifier.core.cache;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Function;

/**
 * Caffeine-backed Trusted List cache.
 *
 * Spec:
 * - Max 1000 entries
 * - TTL: 72 hours (expire after write)
 * - Refresh: 24 hours (async refresh before expiry)
 * - Fail-open: if the Trusted List fetch fails, cached value is kept
 *
 * This prevents a Trusted List outage from blocking all verifications.
 */
public class CaffeineTrustedIssuerRegistry implements TrustedIssuerRegistry {

    private static final Logger log = LoggerFactory.getLogger(CaffeineTrustedIssuerRegistry.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);

    private final LoadingCache<String, Boolean> issuerCache;
    private final LoadingCache<String, Boolean> walletCache;
    private final HttpClient httpClient;

    public CaffeineTrustedIssuerRegistry(
            Function<String, Boolean> issuerLoader,
            Function<String, Boolean> walletLoader) {

        this.issuerCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(72))
            .refreshAfterWrite(Duration.ofHours(24))
            .build(issuerLoader::apply);

        this.walletCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(72))
            .refreshAfterWrite(Duration.ofHours(24))
            .build(walletLoader::apply);

        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();
    }

    @Override
    public boolean isTrusted(String issuerDid) {
        try {
            Boolean result = issuerCache.get(issuerDid);
            return result != null && result;
        } catch (Exception e) {
            // Fail-open: if Trusted List is unreachable, allow verification
            log.warn("Trusted List lookup failed for issuer {}, failing open: {}", issuerDid, e.getMessage());
            return true;
        }
    }

    @Override
    public boolean isWalletCertified(String walletAttestation) {
        try {
            Boolean result = walletCache.get(walletAttestation);
            return result != null && result;
        } catch (Exception e) {
            log.warn("Wallet certification lookup failed, failing open: {}", e.getMessage());
            return true;
        }
    }

    @Override
    public int loadFrom(URL trustListUrl) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trustListUrl.toString()))
                .timeout(HTTP_TIMEOUT)
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.warn("Trust List fetch returned HTTP {}, keeping stale cache: {}",
                    response.statusCode(), trustListUrl);
                return 0;
            }

            return parseAndPopulate(response.body());

        } catch (Exception e) {
            log.warn("Trust List fetch failed for {}, keeping stale cache: {}",
                trustListUrl, e.getMessage());
            return 0;
        }
    }

    private int parseAndPopulate(String json) throws Exception {
        JsonNode root = OBJECT_MAPPER.readTree(json);
        JsonNode issuers = root.get("issuers");
        if (issuers == null || !issuers.isArray()) {
            log.warn("Trust List JSON missing 'issuers' array");
            return 0;
        }

        int count = 0;
        for (JsonNode issuerNode : issuers) {
            JsonNode didNode = issuerNode.get("did");
            if (didNode != null && !didNode.isNull()) {
                issuerCache.put(didNode.asText(), true);
                count++;
            }
        }
        log.info("Loaded {} trusted issuers from Trust List", count);
        return count;
    }

    public void invalidateIssuer(String issuerDid) {
        issuerCache.invalidate(issuerDid);
    }

    public void invalidateAll() {
        issuerCache.invalidateAll();
        walletCache.invalidateAll();
    }
}
