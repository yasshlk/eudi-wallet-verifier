package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.controller.VerificationController.InitiateVerificationRequest;
import eu.eudi.verifier.gateway.controller.VerificationController.InitiateVerificationResponse;
import eu.eudi.verifier.gateway.controller.VerificationController.VerificationStatusResponse;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;

@Service
public class VerificationService {

    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ApiKeyResolver apiKeyResolver;
    private final QuotaService quotaService;
    private final MeterRegistry meterRegistry;

    public VerificationService(
            ApiKeyResolver apiKeyResolver,
            QuotaService quotaService,
            MeterRegistry meterRegistry) {
        this.apiKeyResolver = apiKeyResolver;
        this.quotaService = quotaService;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public InitiateVerificationResponse initiateVerification(
            String apiKey,
            InitiateVerificationRequest request) {

        TenantContext tenant = apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new UnauthorizedException("Invalid API key"));

        quotaService.checkAndIncrement(tenant.tenantId());

        String sessionId = generateSessionId();
        String nonce = generateNonce();
        String expiresAt = Instant.now().plus(5, ChronoUnit.MINUTES).toString();

        log.info("Verification initiated: session={} tenant={}", sessionId, tenant.tenantId());
        meterRegistry.counter("eudi.verifications.initiated",
            "tenant", tenant.tenantId()).increment();

        String openid4vpUri = buildOpenId4VpUri(sessionId, nonce, request);

        return new InitiateVerificationResponse(
            sessionId,
            "https://api.eudi-verifier.eu/v1/qr/" + sessionId,
            openid4vpUri,
            expiresAt
        );
    }

    public Optional<VerificationStatusResponse> getStatus(String apiKey, String sessionId) {
        TenantContext tenant = apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new UnauthorizedException("Invalid API key"));

        // In full impl: load from DB, enforce tenant_id = tenant.tenantId()
        log.debug("Status requested: session={} tenant={}", sessionId, tenant.tenantId());
        return Optional.empty(); // Placeholder — DB impl in next iteration
    }

    private String buildOpenId4VpUri(String sessionId, String nonce, InitiateVerificationRequest request) {
        return "openid4vp://authorize" +
            "?response_type=vp_token" +
            "&client_id=https://api.eudi-verifier.eu" +
            "&nonce=" + nonce +
            "&state=" + sessionId +
            "&response_uri=https://api.eudi-verifier.eu/v1/verifications/" + sessionId + "/response";
    }

    private String generateSessionId() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return "vs_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generateNonce() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
