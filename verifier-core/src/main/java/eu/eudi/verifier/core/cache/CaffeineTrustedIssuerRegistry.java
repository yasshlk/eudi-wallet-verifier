package eu.eudi.verifier.core.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    private final LoadingCache<String, Boolean> issuerCache;
    private final LoadingCache<String, Boolean> walletCache;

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

    public void invalidateIssuer(String issuerDid) {
        issuerCache.invalidate(issuerDid);
    }

    public void invalidateAll() {
        issuerCache.invalidateAll();
        walletCache.invalidateAll();
    }
}
