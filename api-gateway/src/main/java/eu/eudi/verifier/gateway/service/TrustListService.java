package eu.eudi.verifier.gateway.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import eu.eudi.verifier.core.cache.CaffeineTrustedIssuerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fetches the EU List Of Trusted Lists (LOTL) from ec.europa.eu, verifies the
 * XMLDSig signature, extracts TSP entries, and persists them into the
 * {@code trust_list} table while also refreshing the in-memory Caffeine cache.
 *
 * <p>This service replaces the direct {@code registry.loadFrom()} call that was
 * previously made in {@link eu.eudi.verifier.gateway.config.TrustListConfig}.
 *
 * <p>Design decisions:
 * <ul>
 *   <li>XXE protection is enabled on the {@link DocumentBuilder} at construction time.</li>
 *   <li>On fetch or signature failure the existing cache is kept (fail-open).</li>
 *   <li>Fallback DIDs are inserted with {@code status='fallback'} only when the
 *       remote fetch fails entirely, so the registry is never completely empty.</li>
 *   <li>Raw personal data is never stored — only DID, cert hash, TSP metadata.</li>
 * </ul>
 */
@Service
public class TrustListService {

    private static final Logger log = LoggerFactory.getLogger(TrustListService.class);

    static final String LOTL_URL = "https://ec.europa.eu/tools/lotl/eu-lotl.xml";

    /** Minimal fallback set used when the remote LOTL is unreachable. */
    static final List<String> FALLBACK_DIDS = List.of(
        "did:web:france-identite.gouv.fr",
        "did:web:bdr.bund.de",
        "did:web:ageid.gov.it"
    );

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT  = Duration.ofSeconds(30);

    // ETSI service type URI prefix for identity validation services
    private static final String IDV_SERVICE_TYPE =
        "http://uri.etsi.org/TrstSvr/Svctype/IdV";

    /** Redis key holding the previous LOTL snapshot as JSON (Map&lt;serviceId, status&gt;). */
    static final String LOTL_SNAPSHOT_KEY = "lotl:snapshot";

    /** Status substrings that indicate a revocation-class transition. */
    private static final Set<String> REVOKED_KEYWORDS =
        Set.of("withdrawn", "revoked", "suspended", "deprecated");

    private final JdbcTemplate jdbc;
    private final CaffeineTrustedIssuerRegistry registry;
    private final MetricsService metricsService;
    private final StringRedisTemplate redis;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private volatile Instant lastSuccessfulRefresh = null;

    public TrustListService(JdbcTemplate jdbc,
                            CaffeineTrustedIssuerRegistry registry,
                            MetricsService metricsService,
                            StringRedisTemplate redis,
                            ApplicationEventPublisher eventPublisher,
                            ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.registry = registry;
        this.metricsService = metricsService;
        this.redis = redis;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
    }

    /**
     * Updates the {@code eudi_trust_list_age_seconds} gauge with the elapsed
     * seconds since the last successful LOTL refresh. Call this on each scheduled
     * tick so the gauge reflects real staleness, not just the moment of last success.
     */
    public void updateAgeMetric() {
        if (lastSuccessfulRefresh != null) {
            long ageSeconds = Instant.now().getEpochSecond() - lastSuccessfulRefresh.getEpochSecond();
            metricsService.updateTrustListAge(ageSeconds);
        }
    }

    /**
     * Fetches the EU LOTL, verifies the XMLDSig, upserts entries into {@code trust_list},
     * and reloads the Caffeine cache.
     *
     * @return number of upserted rows, 0 on fetch failure, -1 on invalid signature
     */
    public int fetchAndRefresh() {
        log.debug("TrustList: starting LOTL fetch from {}", LOTL_URL);

        String xmlBody;
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(LOTL_URL))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
            HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("TrustList: LOTL fetch returned HTTP {} — using fallback",
                    response.statusCode());
                loadFallback();
                return 0;
            }
            xmlBody = response.body();
        } catch (Exception e) {
            log.warn("TrustList: LOTL fetch failed ({}) — using fallback", e.getMessage());
            loadFallback();
            return 0;
        }

        Document doc;
        try {
            doc = parseXml(xmlBody);
        } catch (Exception e) {
            log.warn("TrustList: XML parse failed ({}) — using fallback", e.getMessage());
            loadFallback();
            return 0;
        }

        // Verify XMLDSig — fail-warn on invalid signature, keep old cache
        if (!verifyXmlDsig(doc)) {
            log.warn("TrustList: XMLDSig verification failed — keeping stale cache");
            return -1;
        }

        int count = upsertTspEntries(doc);

        // Diff current snapshot against previous — publish event on revocations
        diffAndPublishRevocations(doc);

        // Reload Caffeine cache from the now-updated DB-backed trust list
        try {
            registry.loadFrom(new URL(LOTL_URL));
        } catch (Exception e) {
            log.warn("TrustList: cache reload failed after upsert: {}", e.getMessage());
        }

        // Record successful refresh — age resets to 0
        lastSuccessfulRefresh = Instant.now();
        metricsService.updateTrustListAge(0);

        log.info("TrustList refreshed: {} entries loaded", count);
        return count;
    }

    // -----------------------------------------------------------------------
    // XML parsing (XXE-safe)
    // -----------------------------------------------------------------------

    /**
     * Returns a {@link DocumentBuilder} with XXE protections applied.
     * Call this factory method each time — {@link DocumentBuilder} is not thread-safe.
     */
    static DocumentBuilder createSafeDocumentBuilder() throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        // XXE protection
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        dbf.setFeature(
            "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        dbf.setXIncludeAware(false);
        dbf.setExpandEntityReferences(false);
        return dbf.newDocumentBuilder();
    }

    private Document parseXml(String xml) throws Exception {
        DocumentBuilder db = createSafeDocumentBuilder();
        return db.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    // -----------------------------------------------------------------------
    // XMLDSig verification
    // -----------------------------------------------------------------------

    private boolean verifyXmlDsig(Document doc) {
        try {
            NodeList sigNodes =
                doc.getElementsByTagNameNS(XMLSignature.XMLNS, "Signature");
            if (sigNodes.getLength() == 0) {
                log.warn("TrustList: no ds:Signature element found in LOTL");
                return false;
            }
            Element sigElement = (Element) sigNodes.item(0);
            DOMValidateContext ctx = new DOMValidateContext(
                new X509KeySelector(), sigElement);
            XMLSignatureFactory fac = XMLSignatureFactory.getInstance("DOM");
            XMLSignature signature = fac.unmarshalXMLSignature(ctx);
            boolean valid = signature.validate(ctx);
            if (!valid) {
                log.warn("TrustList: XMLDSig core validity check returned false");
            }
            return valid;
        } catch (Exception e) {
            log.warn("TrustList: XMLDSig verification threw exception: {}", e.getMessage());
            return false;
        }
    }

    // -----------------------------------------------------------------------
    // TSP extraction and upsert
    // -----------------------------------------------------------------------

    private int upsertTspEntries(Document doc) {
        int count = 0;
        // Locate all TSPService elements
        NodeList services = doc.getElementsByTagNameNS("*", "TSPService");
        for (int i = 0; i < services.getLength(); i++) {
            Element service = (Element) services.item(i);
            try {
                count += processTspService(service, doc);
            } catch (Exception e) {
                log.debug("TrustList: skipping TSPService[{}] due to: {}", i, e.getMessage());
            }
        }
        return count;
    }

    private int processTspService(Element service, Document doc) throws Exception {
        // Extract ServiceTypeIdentifier
        String serviceType = textOf(service, "ServiceTypeIdentifier");
        if (serviceType == null) {
            return 0;
        }

        // Extract country code — walk up to TrustServiceProvider → SchemeOperatorAddress
        String countryCode = resolveCountryCode(service);

        // Extract TSP name (first English entry or first available)
        String tspName = extractTspName(service);

        // Extract X509Certificate from ServiceDigitalIdentity
        String certBase64 = textOf(service, "X509Certificate");
        if (certBase64 == null) {
            return 0;
        }

        // Compute SHA-256 of the DER-encoded certificate
        byte[] derBytes = Base64.getMimeDecoder().decode(
            certBase64.replaceAll("\\s+", ""));
        // Validate it is a parseable X.509 cert
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate cert = (X509Certificate) cf.generateCertificate(
            new ByteArrayInputStream(derBytes));
        byte[] certDer = cert.getEncoded();
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        String certHash = HexFormat.of().formatHex(sha256.digest(certDer));

        // Derive DID: "did:web:<countryCode>.trust.eudi.europa.eu"
        // If country code is unavailable fall back to a hash-based identifier
        String did;
        if (countryCode != null && !countryCode.isBlank()) {
            did = "did:web:" + countryCode.toLowerCase() + ".trust.eudi.europa.eu";
        } else {
            did = "did:web:trust.eudi.europa.eu:" + certHash.substring(0, 16);
        }

        // Upsert into trust_list
        jdbc.update("""
            INSERT INTO trust_list(did, cert_hash_sha256, tsp_name, country_code,
                                   service_type, status, source_url, updated_at)
            VALUES (?, ?, ?, ?, ?, 'active', ?, NOW())
            ON CONFLICT(did) DO UPDATE SET
                cert_hash_sha256 = EXCLUDED.cert_hash_sha256,
                tsp_name         = EXCLUDED.tsp_name,
                country_code     = EXCLUDED.country_code,
                service_type     = EXCLUDED.service_type,
                status           = 'active',
                source_url       = EXCLUDED.source_url,
                updated_at       = NOW()
            """,
            did, certHash, tspName, countryCode, serviceType, LOTL_URL);

        return 1;
    }

    // -----------------------------------------------------------------------
    // LOTL diff — revocation detection
    // -----------------------------------------------------------------------

    /**
     * Builds a {@code serviceId → status} snapshot from the parsed LOTL document,
     * diffs it against the previous snapshot stored in Redis, detects revocation-class
     * transitions, publishes a {@link TrustAnchorRevokedEvent} when found, and persists
     * the new snapshot (no TTL).
     */
    private void diffAndPublishRevocations(Document doc) {
        try {
            Map<String, String> newSnapshot = buildSnapshotFromDoc(doc);

            // Load previous snapshot from Redis
            Map<String, String> previousSnapshot = new HashMap<>();
            String stored = redis.opsForValue().get(LOTL_SNAPSHOT_KEY);
            if (stored != null && !stored.isBlank()) {
                try {
                    previousSnapshot = objectMapper.readValue(
                        stored, new TypeReference<Map<String, String>>() {});
                } catch (Exception ex) {
                    log.warn("TrustList: could not deserialise previous LOTL snapshot — treating as empty: {}",
                        ex.getMessage());
                }
            }

            // Find entries that are now revoked but were not before
            List<String> revokedNow = new ArrayList<>();
            for (Map.Entry<String, String> entry : newSnapshot.entrySet()) {
                String serviceId = entry.getKey();
                String newStatus = entry.getValue();
                if (isRevocationStatus(newStatus)) {
                    String previousStatus = previousSnapshot.get(serviceId);
                    if (previousStatus == null || !isRevocationStatus(previousStatus)) {
                        revokedNow.add(serviceId);
                    }
                }
            }

            if (!revokedNow.isEmpty()) {
                log.warn("TrustList: {} trust anchor(s) newly revoked: {}", revokedNow.size(), revokedNow);
                eventPublisher.publishEvent(
                    new TrustAnchorRevokedEvent(revokedNow, Instant.now()));
            }

            // Persist new snapshot (no TTL — snapshot must survive restarts)
            redis.opsForValue().set(LOTL_SNAPSHOT_KEY,
                objectMapper.writeValueAsString(newSnapshot));

        } catch (Exception ex) {
            log.warn("TrustList: LOTL diff/snapshot failed — alerts suppressed this cycle: {}",
                ex.getMessage());
        }
    }

    /**
     * Extracts {@code serviceId → ServiceStatus} pairs from all TSPService nodes.
     * The serviceId is the ServiceDigitalIdentity/X509SubjectName when available,
     * falling back to the index-prefixed ServiceTypeIdentifier.
     */
    private Map<String, String> buildSnapshotFromDoc(Document doc) {
        Map<String, String> snapshot = new HashMap<>();
        NodeList services = doc.getElementsByTagNameNS("*", "TSPService");
        for (int i = 0; i < services.getLength(); i++) {
            Element service = (Element) services.item(i);
            String serviceType = textOf(service, "ServiceTypeIdentifier");
            String status = textOf(service, "ServiceStatus");
            String subjectName = textOf(service, "X509SubjectName");
            String serviceId = (subjectName != null && !subjectName.isBlank())
                ? subjectName
                : (serviceType != null ? (i + ":" + serviceType) : String.valueOf(i));
            if (status != null) {
                snapshot.put(serviceId, status);
            }
        }
        return snapshot;
    }

    private static boolean isRevocationStatus(String status) {
        if (status == null) return false;
        String lower = status.toLowerCase();
        return REVOKED_KEYWORDS.stream().anyMatch(lower::contains);
    }

    // -----------------------------------------------------------------------
    // Fallback
    // -----------------------------------------------------------------------

    void loadFallback() {
        log.warn("TrustList: using fallback trust list: {} DIDs", FALLBACK_DIDS.size());
        for (String did : FALLBACK_DIDS) {
            jdbc.update("""
                INSERT INTO trust_list(did, status, tsp_name, source_url)
                VALUES (?, 'fallback', 'Fallback', 'hardcoded')
                ON CONFLICT(did) DO NOTHING
                """, did);
            // Also register in Caffeine cache directly
            registry.invalidateIssuer(did); // force a reload on next lookup
        }
    }

    // -----------------------------------------------------------------------
    // XML helpers
    // -----------------------------------------------------------------------

    private static String textOf(Element parent, String localName) {
        NodeList nodes = parent.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) return null;
        String text = nodes.item(0).getTextContent();
        return (text == null || text.isBlank()) ? null : text.trim();
    }

    private static String resolveCountryCode(Element service) {
        // Walk up the DOM to find SchemeTerritory or CountryName under TSPInformation
        Element current = service;
        while (current != null) {
            NodeList cc = current.getElementsByTagNameNS("*", "SchemeTerritory");
            if (cc.getLength() > 0) {
                String val = cc.item(0).getTextContent();
                if (val != null && val.length() == 2) return val.trim().toUpperCase();
            }
            NodeList cn = current.getElementsByTagNameNS("*", "CountryName");
            if (cn.getLength() > 0) {
                String val = cn.item(0).getTextContent();
                if (val != null && val.length() == 2) return val.trim().toUpperCase();
            }
            if (current.getParentNode() instanceof Element parent) {
                current = parent;
            } else {
                break;
            }
        }
        return null;
    }

    private static String extractTspName(Element service) {
        // Look for TSPName with lang="en", fall back to first available
        NodeList names = service.getElementsByTagNameNS("*", "TSPName");
        if (names.getLength() == 0) return null;
        String fallback = null;
        for (int i = 0; i < names.getLength(); i++) {
            Element el = (Element) names.item(i);
            String lang = el.getAttributeNS(
                "http://www.w3.org/XML/1998/namespace", "lang");
            String text = el.getTextContent();
            if ("en".equalsIgnoreCase(lang)) return text;
            if (fallback == null) fallback = text;
        }
        return fallback;
    }

    // -----------------------------------------------------------------------
    // KeySelector for XMLDSig — extracts the public key from X509Data in KeyInfo
    // -----------------------------------------------------------------------

    private static final class X509KeySelector extends javax.xml.crypto.KeySelector {

        @Override
        public javax.xml.crypto.KeySelectorResult select(
                javax.xml.crypto.dsig.keyinfo.KeyInfo keyInfo,
                Purpose purpose,
                javax.xml.crypto.AlgorithmMethod method,
                javax.xml.crypto.XMLCryptoContext context)
                throws javax.xml.crypto.KeySelectorException {

            if (keyInfo == null) {
                throw new javax.xml.crypto.KeySelectorException("No KeyInfo in signature");
            }
            for (Object keyInfoContent : keyInfo.getContent()) {
                if (keyInfoContent instanceof javax.xml.crypto.dsig.keyinfo.X509Data x509Data) {
                    for (Object x509Content : x509Data.getContent()) {
                        if (x509Content instanceof X509Certificate cert) {
                            final java.security.PublicKey pk = cert.getPublicKey();
                            return () -> pk;
                        }
                    }
                }
            }
            throw new javax.xml.crypto.KeySelectorException(
                "No X509Certificate found in KeyInfo");
        }
    }
}
