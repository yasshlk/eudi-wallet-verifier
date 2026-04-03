package eu.eudi.verifier.core.model;

import java.time.Instant;
import java.util.Map;

/**
 * Immutable verification result. Never stores raw VP token — only disclosed claims.
 */
public record VerificationResult(
    String sessionId,
    String tenantId,
    boolean verified,
    FailureReason failureReason,
    DisclosedClaims disclosedClaims,
    Instant verifiedAt
) {
    public enum FailureReason {
        CREDENTIAL_EXPIRED,
        CREDENTIAL_REVOKED,
        ISSUER_NOT_TRUSTED,
        WALLET_NOT_CERTIFIED,
        PRESENTATION_EXPIRED,
        NONCE_REPLAY,
        SIGNATURE_INVALID,
        MISSING_ATTRIBUTES,
        SESSION_TIMEOUT,
        UNSUPPORTED_FORMAT
    }

    public record DisclosedClaims(
        String credentialType,
        String issuer,
        Map<String, Object> claims
    ) {}

    public static VerificationResult success(
            String sessionId, String tenantId,
            DisclosedClaims disclosedClaims) {
        return new VerificationResult(sessionId, tenantId, true, null, disclosedClaims, Instant.now());
    }

    public static VerificationResult failure(
            String sessionId, String tenantId, FailureReason reason) {
        return new VerificationResult(sessionId, tenantId, false, reason, null, Instant.now());
    }
}
