package eu.eudi.verifier.core;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import eu.eudi.verifier.core.credential.MdocVpHandler;
import eu.eudi.verifier.core.credential.SdJwtVpHandler;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenDispatcher;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Gate 5 — ARF Conformance Smoke Test.
 *
 * Verifies the core dispatcher correctly routes and validates per
 * Architecture Reference Framework v1.4, Section 6.3 (Relying Party requirements):
 * - VC-01: SD-JWT PID happy path → verified=true
 * - VC-02: SD-JWT mDL → verified=true
 * - VC-03: Expired credential → CREDENTIAL_EXPIRED
 * - VC-04: Untrusted issuer → ISSUER_NOT_TRUSTED
 * - VC-05: No handler registered → UNSUPPORTED_FORMAT
 * - VC-06: DisclosedClaims canonical shape {credential_type, issuer, claims{}}
 * - VC-07: Wrong signing key → SIGNATURE_INVALID
 * - VC-08: SD-JWT format detection (tilde separator)
 */
class ArfConformanceSmokeTest {

    private static ECKey issuerKey;
    private static TrustedIssuerRegistry trustedIssuers;

    @BeforeAll
    static void setup() throws Exception {
        issuerKey = new ECKeyGenerator(Curve.P_256).generate();
        trustedIssuers = mock(TrustedIssuerRegistry.class);
        when(trustedIssuers.isTrusted(anyString())).thenReturn(true);
        when(trustedIssuers.isWalletCertified(anyString())).thenReturn(true);
    }

    @Test
    void vc01_sdJwtPid_happyPath_verifiedTrue() throws Exception {
        var dispatcher = buildDispatcher(issuerKey);
        String vpToken = buildValidSdJwt("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:abc123");

        VerificationResult result = dispatcher.dispatch(vpToken, buildRequest());

        assertTrue(result.verified(), "VC-01: SD-JWT PID happy path must verify");
        assertNotNull(result.disclosedClaims(), "VC-01: disclosedClaims must be present");
        assertEquals("eu.europa.ec.eudi.pid.1", result.disclosedClaims().credentialType());
        assertNotNull(result.disclosedClaims().issuer());
    }

    @Test
    void vc02_sdJwtMdl_happyPath_verifiedTrue() throws Exception {
        var dispatcher = buildDispatcher(issuerKey);
        String vpToken = buildValidSdJwt("org.iso.18013.5.1.mDL", "did:x509:0:sha256:def456");

        VerificationResult result = dispatcher.dispatch(vpToken, buildRequest());

        assertTrue(result.verified(), "VC-02: SD-JWT mDL must verify");
        assertEquals("org.iso.18013.5.1.mDL", result.disclosedClaims().credentialType());
    }

    @Test
    void vc03_expiredCredential_producesCredentialExpired() throws Exception {
        var dispatcher = buildDispatcher(issuerKey);
        String expired = buildExpiredSdJwt("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:abc123");

        VerificationResult result = dispatcher.dispatch(expired, buildRequest());

        assertFalse(result.verified(), "VC-03: Expired credential must not verify");
        assertEquals(VerificationResult.FailureReason.CREDENTIAL_EXPIRED, result.failureReason());
    }

    @Test
    void vc04_untrustedIssuer_producesIssuerNotTrusted() throws Exception {
        TrustedIssuerRegistry untrusted = mock(TrustedIssuerRegistry.class);
        when(untrusted.isTrusted(anyString())).thenReturn(false);

        var dispatcher = new VpTokenDispatcher(
            List.of(new SdJwtVpHandler(issuerKey.toPublicJWK()), new MdocVpHandler()),
            untrusted
        );
        String vpToken = buildValidSdJwt("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:untrusted");

        VerificationResult result = dispatcher.dispatch(vpToken, buildRequest());

        assertFalse(result.verified(), "VC-04: Untrusted issuer must not verify");
        assertEquals(VerificationResult.FailureReason.ISSUER_NOT_TRUSTED, result.failureReason());
    }

    @Test
    void vc05_noHandlerRegistered_producesUnsupportedFormat() {
        var emptyDispatcher = new VpTokenDispatcher(List.of(), trustedIssuers);

        VerificationResult result = emptyDispatcher.dispatch("header.payload.sig~", buildRequest());

        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.UNSUPPORTED_FORMAT, result.failureReason(),
            "VC-05: No handler → UNSUPPORTED_FORMAT");
    }

    @Test
    void vc06_disclosedClaims_hasCanonicalShape() throws Exception {
        var dispatcher = buildDispatcher(issuerKey);
        String vpToken = buildValidSdJwt("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:abc123");

        VerificationResult result = dispatcher.dispatch(vpToken, buildRequest());

        assertTrue(result.verified());
        // ARF canonical shape: {credential_type, issuer, claims{}}
        assertNotNull(result.disclosedClaims().credentialType(), "Shape: credential_type required");
        assertNotNull(result.disclosedClaims().issuer(), "Shape: issuer required");
        assertNotNull(result.disclosedClaims().claims(), "Shape: claims map required");
    }

    @Test
    void vc07_wrongSigningKey_producesSignatureInvalid() throws Exception {
        ECKey differentKey = new ECKeyGenerator(Curve.P_256).generate();
        // Dispatcher configured with issuerKey.toPublicJWK(), token signed with differentKey
        var dispatcher = new VpTokenDispatcher(
            List.of(new SdJwtVpHandler(issuerKey.toPublicJWK()), new MdocVpHandler()),
            trustedIssuers
        );
        String wronglySigned = buildSdJwtWithKey("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:abc", differentKey);

        VerificationResult result = dispatcher.dispatch(wronglySigned, buildRequest());

        assertFalse(result.verified(), "VC-07: Wrong key → must not verify");
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void vc08_sdJwtFormatDetection_tildeRequired() throws Exception {
        var dispatcher = buildDispatcher(issuerKey);
        String token = buildValidSdJwt("eu.europa.ec.eudi.pid.1", "did:x509:0:sha256:abc123");

        assertTrue(token.contains("~"), "SD-JWT VP must contain tilde separator per ARF spec");

        VerificationResult result = dispatcher.dispatch(token, buildRequest());
        assertTrue(result.verified());
    }

    // ── Helpers ───────────────────────────────────────────────────

    private VpTokenDispatcher buildDispatcher(ECKey key) {
        return new VpTokenDispatcher(
            List.of(new SdJwtVpHandler(key.toPublicJWK()), new MdocVpHandler()),
            trustedIssuers
        );
    }

    private String buildValidSdJwt(String vct, String issuer) throws Exception {
        return buildSdJwtWithKey(vct, issuer, issuerKey);
    }

    private String buildSdJwtWithKey(String vct, String issuer, ECKey key) throws Exception {
        var claims = new JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject("user-test")
            .claim("vct", vct)
            .expirationTime(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
            .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.ES256), claims);
        jwt.sign(new ECDSASigner(key));
        return jwt.serialize() + "~";
    }

    private String buildExpiredSdJwt(String vct, String issuer) throws Exception {
        var claims = new JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject("user-test")
            .claim("vct", vct)
            .expirationTime(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
            .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.ES256), claims);
        jwt.sign(new ECDSASigner(issuerKey));
        return jwt.serialize() + "~";
    }

    private VerificationRequest buildRequest() {
        return new VerificationRequest("tenant-1", "nonce-smoke-test", "https://example.com", null);
    }
}
