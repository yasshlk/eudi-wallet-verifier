package eu.eudi.verifier.core.credential;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.SignedJWT;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenHandler;
import eu.eudi.verifier.core.protocol.VpTokenParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles SD-JWT VC credential format (draft-ietf-oauth-sd-jwt-vc).
 *
 * Token format: &lt;Issuer-signed JWT&gt;~&lt;Disclosure 1&gt;~&lt;Disclosure 2&gt;~[KB-JWT]
 *
 * JWS allowlist: ES256 and ES384 only.
 * alg:none, RS256, HS256 are explicitly rejected.
 */
public class SdJwtVpHandler implements VpTokenHandler<SdJwtVpHandler.SdJwtVpToken> {

    private static final Logger log = LoggerFactory.getLogger(SdJwtVpHandler.class);

    /** Only ES256 and ES384 are accepted — alg:none and RS256 are rejected. */
    private static final Set<JWSAlgorithm> ALLOWED_ALGORITHMS = Set.of(
        JWSAlgorithm.ES256,
        JWSAlgorithm.ES384
    );

    private final ECKey issuerPublicKey;

    public SdJwtVpHandler(ECKey issuerPublicKey) {
        this.issuerPublicKey = issuerPublicKey;
    }

    @Override
    public CredentialFormat supportedFormat() {
        return CredentialFormat.SD_JWT_VC;
    }

    @Override
    public String supportedMediaType() {
        return "application/sd-jwt";
    }

    @Override
    public SdJwtVpToken parse(String rawVpToken) throws VpTokenParseException {
        String[] parts = rawVpToken.split("~");
        if (parts.length < 1) {
            throw new VpTokenParseException("SD-JWT token has no parts");
        }
        try {
            SignedJWT issuerJwt = SignedJWT.parse(parts[0]);
            List<String> disclosures = Arrays.asList(parts).subList(1, parts.length);
            return new SdJwtVpToken(issuerJwt, disclosures);
        } catch (ParseException e) {
            throw new VpTokenParseException("Failed to parse SD-JWT issuer JWT: " + e.getMessage(), e);
        }
    }

    @Override
    public VerificationResult validate(
            SdJwtVpToken token,
            VerificationRequest request,
            TrustedIssuerRegistry trustedIssuers) {

        String sessionId = request.nonce();
        String tenantId = request.tenantId();

        // 1. Algorithm allowlist check
        JWSAlgorithm alg = token.issuerJwt().getHeader().getAlgorithm();
        if (!ALLOWED_ALGORITHMS.contains(alg)) {
            log.warn("Rejected algorithm {} in session {}", alg, sessionId);
            return VerificationResult.failure(sessionId, tenantId,
                VerificationResult.FailureReason.SIGNATURE_INVALID);
        }

        // 2. Signature verification
        try {
            JWSVerifier verifier = new ECDSAVerifier(issuerPublicKey);
            if (!token.issuerJwt().verify(verifier)) {
                log.warn("SD-JWT signature invalid in session {}", sessionId);
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.SIGNATURE_INVALID);
            }
        } catch (Exception e) {
            log.warn("Signature verification error in session {}: {}", sessionId, e.getMessage());
            return VerificationResult.failure(sessionId, tenantId,
                VerificationResult.FailureReason.SIGNATURE_INVALID);
        }

        // 3. Expiry check
        try {
            var claims = token.issuerJwt().getJWTClaimsSet();
            if (claims.getExpirationTime() != null &&
                claims.getExpirationTime().toInstant().isBefore(Instant.now())) {
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.CREDENTIAL_EXPIRED);
            }

            // 4. Issuer trust check
            String issuer = claims.getIssuer();
            if (!trustedIssuers.isTrusted(issuer)) {
                log.warn("Issuer not trusted: {} in session {}", issuer, sessionId);
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.ISSUER_NOT_TRUSTED);
            }

            // 5. Build disclosed claims from disclosures
            Map<String, Object> disclosedAttributes = extractDisclosures(token.disclosures());
            String credentialType = (String) claims.getClaim("vct");
            var disclosedClaims = new VerificationResult.DisclosedClaims(
                credentialType != null ? credentialType : "eu.europa.ec.eudi.pid.1",
                issuer,
                disclosedAttributes
            );

            return VerificationResult.success(sessionId, tenantId, disclosedClaims);

        } catch (Exception e) {
            log.error("Unexpected error validating SD-JWT in session {}: {}", sessionId, e.getMessage());
            return VerificationResult.failure(sessionId, tenantId,
                VerificationResult.FailureReason.SIGNATURE_INVALID);
        }
    }

    /**
     * Decode SD-JWT disclosures. Each disclosure is base64url(json([salt, claim_name, claim_value])).
     * This is a simplified implementation — production would use the full SD-JWT library.
     */
    private Map<String, Object> extractDisclosures(List<String> disclosures) {
        Map<String, Object> claims = new HashMap<>();
        for (String disclosure : disclosures) {
            try {
                byte[] decoded = java.util.Base64.getUrlDecoder().decode(disclosure);
                String json = new String(decoded);
                // json format: ["salt", "claim_name", "claim_value"]
                // Simplified extraction — real impl uses Jackson/Gson
                if (json.startsWith("[")) {
                    String[] parts = json.replaceAll("[\\[\\]\"]", "").split(",");
                    if (parts.length >= 3) {
                        claims.put(parts[1].trim(), parts[2].trim());
                    }
                }
            } catch (Exception e) {
                log.debug("Skipping malformed disclosure: {}", e.getMessage());
            }
        }
        return claims;
    }

    public record SdJwtVpToken(SignedJWT issuerJwt, List<String> disclosures) {}
}
