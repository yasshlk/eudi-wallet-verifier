package eu.eudi.verifier.core;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import eu.eudi.verifier.core.credential.SdJwtVpHandler;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenParseException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Gate 4 — JWS algorithm allowlist.
 * Only ES256 and ES384 are accepted.
 * alg:none, RS256, HS256 are explicitly rejected.
 */
class JwsAlgorithmAllowlistTest {

    private static ECKey es256Key;
    private static ECKey es384Key;
    private static RSAKey rsaKey;
    private static TrustedIssuerRegistry trustedIssuers;

    @BeforeAll
    static void generateKeys() throws Exception {
        es256Key = new ECKeyGenerator(Curve.P_256).generate();
        es384Key = new ECKeyGenerator(Curve.P_384).generate();
        rsaKey   = new RSAKeyGenerator(2048).generate();
        trustedIssuers = mock(TrustedIssuerRegistry.class);
        when(trustedIssuers.isTrusted(anyString())).thenReturn(true);
    }

    // ── Allowed algorithms ────────────────────────────────────────

    @Test
    void es256_isAccepted() throws Exception {
        var handler = new SdJwtVpHandler(es256Key.toPublicJWK());
        String token = signedSdJwt(JWSAlgorithm.ES256, es256Key, Instant.now().plus(1, ChronoUnit.HOURS));

        VerificationResult result = handler.validate(handler.parse(token), buildRequest(), trustedIssuers);

        assertTrue(result.verified(), "ES256 must be accepted");
    }

    @Test
    void es384_isAccepted() throws Exception {
        var handler = new SdJwtVpHandler(es384Key.toPublicJWK());
        String token = signedSdJwt(JWSAlgorithm.ES384, es384Key, Instant.now().plus(1, ChronoUnit.HOURS));

        VerificationResult result = handler.validate(handler.parse(token), buildRequest(), trustedIssuers);

        assertTrue(result.verified(), "ES384 must be accepted");
    }

    // ── Blocked algorithms ────────────────────────────────────────

    @Test
    void rs256_isRejected() throws Exception {
        // Token is RS256-signed but handler only accepts ES256/ES384
        var handler = new SdJwtVpHandler(es256Key.toPublicJWK());
        String token = signedRsaSdJwt(JWSAlgorithm.RS256);

        VerificationResult result = handler.validate(handler.parse(token), buildRequest(), trustedIssuers);

        assertFalse(result.verified(), "RS256 must be rejected");
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void algNone_isRejectedAtParseTime() {
        // alg:none produces a PlainJWT — SignedJWT.parse() rejects it
        var handler = new SdJwtVpHandler(es256Key.toPublicJWK());
        String algNoneToken = "eyJhbGciOiJub25lIn0.eyJzdWIiOiJ0ZXN0In0.~";

        assertThrows(VpTokenParseException.class, () -> handler.parse(algNoneToken),
            "alg:none must be rejected at parse stage");
    }

    // ── Expiry and trust checks ───────────────────────────────────

    @Test
    void expiredCredential_isRejected() throws Exception {
        var handler = new SdJwtVpHandler(es256Key.toPublicJWK());
        String token = signedSdJwt(JWSAlgorithm.ES256, es256Key, Instant.now().minus(1, ChronoUnit.HOURS));

        VerificationResult result = handler.validate(handler.parse(token), buildRequest(), trustedIssuers);

        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.CREDENTIAL_EXPIRED, result.failureReason());
    }

    @Test
    void untrustedIssuer_isRejected() throws Exception {
        TrustedIssuerRegistry untrusted = mock(TrustedIssuerRegistry.class);
        when(untrusted.isTrusted(anyString())).thenReturn(false);

        var handler = new SdJwtVpHandler(es256Key.toPublicJWK());
        String token = signedSdJwt(JWSAlgorithm.ES256, es256Key, Instant.now().plus(1, ChronoUnit.HOURS));

        VerificationResult result = handler.validate(handler.parse(token), buildRequest(), untrusted);

        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.ISSUER_NOT_TRUSTED, result.failureReason());
    }

    // ── Helpers ───────────────────────────────────────────────────

    private String signedSdJwt(JWSAlgorithm alg, ECKey key, Instant expiry) throws Exception {
        var claims = new JWTClaimsSet.Builder()
            .issuer("did:x509:0:sha256:abc123")
            .subject("user-1")
            .claim("vct", "eu.europa.ec.eudi.pid.1")
            .expirationTime(Date.from(expiry))
            .build();
        var jwt = new SignedJWT(new JWSHeader(alg), claims);
        jwt.sign(new ECDSASigner(key));
        return jwt.serialize() + "~";
    }

    private String signedRsaSdJwt(JWSAlgorithm alg) throws Exception {
        var claims = new JWTClaimsSet.Builder()
            .issuer("did:x509:0:sha256:abc123")
            .subject("user-1")
            .build();
        var jwt = new SignedJWT(new JWSHeader(alg), claims);
        jwt.sign(new RSASSASigner(rsaKey));
        return jwt.serialize() + "~";
    }

    private VerificationRequest buildRequest() {
        return new VerificationRequest("tenant-1", "nonce-test", "https://example.com", null);
    }
}
