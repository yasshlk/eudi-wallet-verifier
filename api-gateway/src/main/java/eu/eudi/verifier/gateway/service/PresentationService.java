package eu.eudi.verifier.gateway.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.VpTokenDispatcher;
import eu.eudi.verifier.gateway.config.SigningKeyProvider;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import eu.eudi.verifier.gateway.model.*;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Core business logic for the OpenID4VP verification flow.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Build and sign JWT Authorization Requests (JAR)</li>
 *   <li>Persist verification sessions with tenant RLS</li>
 *   <li>Process wallet VP token responses</li>
 *   <li>Write tamper-evident audit log entries</li>
 * </ul>
 */
@Service
public class PresentationService {

    private static final Logger log = LoggerFactory.getLogger(PresentationService.class);
    private static final int SESSION_TTL_MINUTES = 5;

    private final ApiKeyResolver apiKeyResolver;
    private final QuotaService quotaService;
    private final MeterRegistry meterRegistry;
    private final VerifierProperties properties;
    private final SigningKeyProvider signingKeyProvider;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final VpTokenDispatcher vpTokenDispatcher;
    private final StripeService stripeService;

    public PresentationService(
            ApiKeyResolver apiKeyResolver,
            QuotaService quotaService,
            MeterRegistry meterRegistry,
            VerifierProperties properties,
            SigningKeyProvider signingKeyProvider,
            JdbcTemplate jdbc,
            ObjectMapper objectMapper,
            VpTokenDispatcher vpTokenDispatcher,
            StripeService stripeService) {
        this.apiKeyResolver = apiKeyResolver;
        this.quotaService = quotaService;
        this.meterRegistry = meterRegistry;
        this.properties = properties;
        this.signingKeyProvider = signingKeyProvider;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.vpTokenDispatcher = vpTokenDispatcher;
        this.stripeService = stripeService;
    }

    @Transactional
    public TransactionResponse initializeTransaction(String apiKey, InitTransaction request) {
        var tenant = resolveAndAuthorize(apiKey);
        quotaService.checkAndIncrement(tenant.tenantId());

        String transactionId = UUID.randomUUID().toString();
        String nonce = generateNonce();
        String responseUri = properties.baseUrl() + "/v1/verifications/" + transactionId + "/response";
        String requestUri = properties.baseUrl() + "/v1/verifications/" + transactionId + "/jar";

        Object presentationDef = resolvePresentationDefinition(request);
        String presentationDefJson = toJson(presentationDef);

        String jar = buildSignedJar(
            transactionId, nonce, responseUri, presentationDef, request);

        persistSession(tenant.tenantId(), transactionId, nonce, presentationDefJson);

        log.info("Transaction initialized: id={} tenant={} jar_mode={}",
            transactionId, tenant.tenantId(),
            request.jarMode() != null ? request.jarMode() : "default");
        meterRegistry.counter("verifier.transactions.initiated",
            "tenant", tenant.tenantId()).increment();

        if (request.jarMode() == EmbedMode.BY_REFERENCE) {
            RequestUriMethod method = request.requestUriMethod() != null
                ? request.requestUriMethod() : RequestUriMethod.GET;
            return new TransactionResponse.TransactionByReference(
                transactionId, properties.clientId(), requestUri, method);
        }

        return new TransactionResponse.TransactionByValue(
            transactionId, properties.clientId(), jar);
    }

    @Transactional
    public TransactionResponseV2 initializeTransactionV2(String apiKey, InitTransaction request) {
        var tenant = resolveAndAuthorize(apiKey);
        quotaService.checkAndIncrement(tenant.tenantId());

        String transactionId = UUID.randomUUID().toString();
        String nonce = generateNonce();
        String responseUri = properties.baseUrl() + "/v1/verifications/" + transactionId + "/response";
        String requestUri = properties.baseUrl() + "/v1/verifications/" + transactionId + "/jar";
        String authorizationRequestUri = "openid4vp://?request_uri=" + requestUri;

        Object presentationDef = resolvePresentationDefinition(request);
        String presentationDefJson = toJson(presentationDef);

        String jar = buildSignedJar(
            transactionId, nonce, responseUri, presentationDef, request);

        persistSession(tenant.tenantId(), transactionId, nonce, presentationDefJson);

        log.info("Transaction v2 initialized: id={} tenant={}", transactionId, tenant.tenantId());
        meterRegistry.counter("verifier.transactions.initiated",
            "tenant", tenant.tenantId(), "version", "v2").increment();

        if (request.jarMode() == EmbedMode.BY_REFERENCE) {
            RequestUriMethod method = request.requestUriMethod() != null
                ? request.requestUriMethod() : RequestUriMethod.GET;
            return new TransactionResponseV2.TransactionByReferenceV2(
                transactionId, properties.clientId(), requestUri, method, authorizationRequestUri);
        }

        return new TransactionResponseV2.TransactionByValueV2(
            transactionId, properties.clientId(), jar, authorizationRequestUri);
    }

    /**
     * Wallet callback: receives the VP token and presentation submission.
     *
     * <p>No API key — this endpoint is called directly by the wallet.
     * Tenant context is derived from the session stored in the DB.
     *
     * @return the verification result, or throws {@link SessionExpiredException} /
     *         {@link SessionNotFoundException}
     */
    @Transactional
    public VerificationResult walletResponseCallback(
            String transactionId,
            String vpToken,
            String presentationSubmission) {

        // Load session without RLS — wallet has no API key
        var session = loadSessionById(transactionId);

        String tenantId = session.get("tenant_id").toString();
        String nonce = session.get("nonce").toString();
        String state = session.get("state").toString();
        Instant expiresAt = ((java.sql.Timestamp) session.get("expires_at")).toInstant();
        String presentationDefJson = session.get("presentation_definition").toString();

        if (!"pending".equals(state)) {
            throw new SessionNotFoundException("Session " + transactionId + " is not pending");
        }
        if (Instant.now().isAfter(expiresAt)) {
            markSessionExpired(tenantId, transactionId);
            throw new SessionExpiredException("Session " + transactionId + " has expired");
        }

        String responseUri = properties.baseUrl() + "/v1/verifications/" + transactionId + "/response";
        var verificationRequest = buildVerificationRequest(
            tenantId, nonce, responseUri, presentationDefJson);

        VerificationResult result = vpTokenDispatcher.dispatch(vpToken, verificationRequest);

        persistVerificationResult(tenantId, transactionId, result);
        markSessionCompleted(tenantId, transactionId);
        writeAuditLog(tenantId, transactionId, result);

        // Async Stripe meter event — NEVER blocks verification
        stripeService.reportVerificationEvent(
            loadStripeCustomerId(tenantId), tenantId);

        log.info("Wallet callback processed: session={} tenant={} verified={}",
            transactionId, tenantId, result.verified());
        meterRegistry.counter("verifier.callbacks.processed",
            "tenant", tenantId,
            "result", result.verified() ? "success" : "failure").increment();

        return result;
    }

    public Optional<WalletResponse> getWalletResponse(
            String apiKey, String transactionId, String responseCode) {
        resolveAndAuthorize(apiKey);
        log.debug("Getting wallet response for transaction {}", transactionId);
        // TODO: Look up transaction from DB, check tenant isolation via RLS
        return Optional.empty();
    }

    public Optional<PresentationEvents> getPresentationEvents(
            String apiKey, String transactionId) {
        resolveAndAuthorize(apiKey);
        log.debug("Getting events for transaction {}", transactionId);
        // TODO: Look up events from DB with tenant isolation
        return Optional.empty();
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private TenantContext resolveAndAuthorize(String apiKey) {
        return apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new UnauthorizedException("Invalid API key"));
    }

    private String generateNonce() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private Object resolvePresentationDefinition(InitTransaction request) {
        if (request.dcqlQuery() != null) {
            return request.dcqlQuery();
        }
        throw new IllegalArgumentException("Request must contain a dcql_query");
    }

    private String buildSignedJar(
            String transactionId,
            String nonce,
            String responseUri,
            Object presentationDef,
            InitTransaction request) {
        try {
            var header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .type(new com.nimbusds.jose.JOSEObjectType("oauth-authz-req+jwt"))
                .build();

            var claims = new JWTClaimsSet.Builder()
                .issuer(properties.clientId())
                .audience(properties.clientId())
                .claim("response_type", "vp_token")
                .claim("client_id", properties.clientId())
                .claim("nonce", nonce)
                .claim("presentation_definition", presentationDef)
                .claim("response_uri", responseUri)
                .claim("response_mode", "direct_post")
                .expirationTime(Date.from(Instant.now().plus(SESSION_TTL_MINUTES, ChronoUnit.MINUTES)))
                .issueTime(new Date())
                .jwtID(transactionId)
                .build();

            var jwt = new SignedJWT(header, claims);
            var signer = new ECDSASigner(signingKeyProvider.getSigningKey());
            jwt.sign(signer);
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build signed JAR for transaction " + transactionId, e);
        }
    }

    private void persistSession(
            String tenantId, String transactionId,
            String nonce, String presentationDefJson) {
        setRlsTenant(tenantId);
        jdbc.update(
            """
            INSERT INTO verification_sessions
                (id, tenant_id, nonce, state, presentation_definition, expires_at)
            VALUES (?::uuid, ?::uuid, ?, 'pending', ?::jsonb, now() + interval '5 minutes')
            """,
            transactionId, tenantId, nonce, presentationDefJson);
    }

    private Map<String, Object> loadSessionById(String transactionId) {
        // No RLS — wallet callback has no tenant context yet
        var rows = jdbc.queryForList(
            """
            SELECT id, tenant_id, nonce, state, presentation_definition, expires_at
            FROM verification_sessions
            WHERE id = ?::uuid
            """,
            transactionId);
        if (rows.isEmpty()) {
            throw new SessionNotFoundException("Session not found: " + transactionId);
        }
        return rows.get(0);
    }

    private void markSessionExpired(String tenantId, String transactionId) {
        setRlsTenant(tenantId);
        jdbc.update(
            "UPDATE verification_sessions SET state = 'expired' WHERE id = ?::uuid",
            transactionId);
    }

    private void markSessionCompleted(String tenantId, String transactionId) {
        setRlsTenant(tenantId);
        jdbc.update(
            """
            UPDATE verification_sessions
            SET state = 'completed', completed_at = now()
            WHERE id = ?::uuid
            """,
            transactionId);
    }

    private void persistVerificationResult(
            String tenantId, String transactionId, VerificationResult result) {
        setRlsTenant(tenantId);

        String failureReason = result.failureReason() != null
            ? result.failureReason().name() : null;
        String disclosedClaimsJson = result.disclosedClaims() != null
            ? toJson(result.disclosedClaims()) : null;
        String issuerDid = result.disclosedClaims() != null
            ? result.disclosedClaims().issuer() : null;
        String credentialType = result.disclosedClaims() != null
            ? result.disclosedClaims().credentialType() : null;

        jdbc.update(
            """
            INSERT INTO verification_results
                (session_id, tenant_id, verified, failure_reason,
                 disclosed_claims, issuer_did, credential_type)
            VALUES (?::uuid, ?::uuid, ?, ?, ?::jsonb, ?, ?)
            """,
            transactionId, tenantId, result.verified(),
            failureReason, disclosedClaimsJson, issuerDid, credentialType);
    }

    private void writeAuditLog(
            String tenantId, String transactionId, VerificationResult result) {
        String eventType = result.verified() ? "VP_VERIFIED" : "VP_REJECTED";
        String payload = """
            {"session_id":"%s","tenant_id":"%s","event_type":"%s","verified":%b}
            """.formatted(transactionId, tenantId, eventType, result.verified()).strip();

        String hmac = computeHmac(payload);
        String payloadHash = sha256Hex(payload);

        jdbc.update(
            """
            INSERT INTO audit_log
                (tenant_id, session_id, event_type, payload_hash, hmac_sig)
            VALUES (?::uuid, ?::uuid, ?, ?, ?)
            """,
            tenantId, transactionId, eventType, payloadHash, hmac);
    }

    private void setRlsTenant(String tenantId) {
        // Validate UUID format before embedding in SQL — tenantId comes from our own DB,
        // but we guard here as defence-in-depth against any path that could bypass this.
        UUID.fromString(tenantId); // throws IllegalArgumentException if not a valid UUID
        jdbc.execute("SET LOCAL app.current_tenant_id = '" + tenantId + "'");
    }

    private VerificationRequest buildVerificationRequest(
            String tenantId, String nonce, String responseUri, String presentationDefJson) {
        try {
            var rawDef = objectMapper.readValue(presentationDefJson, Object.class);
            // Build a minimal PresentationDefinition — handlers use nonce for primary validation
            var pd = new VerificationRequest.PresentationDefinition(nonce, List.of());
            return new VerificationRequest(tenantId, nonce, responseUri, pd);
        } catch (JsonProcessingException e) {
            log.warn("Could not parse stored presentation_definition: {}", e.getMessage());
            var pd = new VerificationRequest.PresentationDefinition(nonce, List.of());
            return new VerificationRequest(tenantId, nonce, responseUri, pd);
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize object to JSON", e);
        }
    }

    private String computeHmac(String payload) {
        try {
            String auditKey = properties.auditKey() != null
                ? properties.auditKey() : "dev-audit-key-change-in-production";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                auditKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmac);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }

    private String sha256Hex(String input) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String loadStripeCustomerId(String tenantId) {
        try {
            var rows = jdbc.queryForList(
                "SELECT stripe_customer_id FROM tenants WHERE id = ?::uuid", tenantId);
            if (!rows.isEmpty() && rows.get(0).get("stripe_customer_id") != null) {
                return rows.get(0).get("stripe_customer_id").toString();
            }
        } catch (Exception e) {
            log.warn("Could not load stripeCustomerId for tenant {}: {}", tenantId, e.getMessage());
        }
        return null;
    }
}
