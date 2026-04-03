package eu.eudi.verifier.core.credential;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenParseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SdJwtVpHandlerTest {

    private ECKey issuerKeyPair;
    private SdJwtVpHandler handler;
    private TrustedIssuerRegistry trustedIssuers;
    private VerificationRequest request;

    @BeforeEach
    void setUp() throws Exception {
        issuerKeyPair = new ECKeyGenerator(Curve.P_256).generate();
        handler = new SdJwtVpHandler(issuerKeyPair.toPublicJWK());
        trustedIssuers = mock(TrustedIssuerRegistry.class);
        request = new VerificationRequest("tenant-1", "nonce-test", "https://rp.example.com", null);
    }

    @Test
    void supportedFormat_isSD_JWT_VC() {
        assertEquals(SdJwtVpHandler.CredentialFormat.SD_JWT_VC, handler.supportedFormat());
    }

    @Test
    void parse_validSdJwtToken_succeeds() throws Exception {
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:trusted", null) + "~";
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        assertNotNull(token);
        assertNotNull(token.issuerJwt());
    }

    @Test
    void parse_invalidJwt_throwsVpTokenParseException() {
        assertThrows(VpTokenParseException.class, () ->
            handler.parse("not-a-jwt~"));
    }

    @Test
    void parse_tokenWithDisclosures_extractsDisclosures() throws Exception {
        String disclosure = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("[\"salt\",\"given_name\",\"Alice\"]".getBytes());
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:trusted", null) + "~" + disclosure;
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        assertEquals(1, token.disclosures().size());
        assertEquals(disclosure, token.disclosures().get(0));
    }

    @Test
    void validate_validToken_trustedIssuer_returnsSuccess() throws Exception {
        when(trustedIssuers.isTrusted("did:x509:trusted")).thenReturn(true);
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:trusted", null) + "~";
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertTrue(result.verified());
        assertNull(result.failureReason());
        assertNotNull(result.disclosedClaims());
    }

    @Test
    void validate_expiredToken_returnsCredentialExpired() throws Exception {
        when(trustedIssuers.isTrusted(any())).thenReturn(true);
        Date pastExpiry = Date.from(Instant.now().minusSeconds(3600));
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:trusted", pastExpiry) + "~";
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.CREDENTIAL_EXPIRED, result.failureReason());
    }

    @Test
    void validate_untrustedIssuer_returnsIssuerNotTrusted() throws Exception {
        when(trustedIssuers.isTrusted("did:x509:untrusted")).thenReturn(false);
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:untrusted", null) + "~";
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.ISSUER_NOT_TRUSTED, result.failureReason());
    }

    @Test
    void validate_wrongSigningKey_returnsSignatureInvalid() throws Exception {
        // Sign with a DIFFERENT key than the handler was constructed with
        ECKey otherKey = new ECKeyGenerator(Curve.P_256).generate();
        String rawToken = buildSignedJwt(otherKey, "did:x509:trusted", null) + "~";
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void validate_withDisclosures_includesClaimsInResult() throws Exception {
        when(trustedIssuers.isTrusted("did:x509:trusted")).thenReturn(true);
        String disclosure = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("[\"salt\",\"given_name\",\"Alice\"]".getBytes());
        String rawToken = buildSignedJwt(issuerKeyPair, "did:x509:trusted", null) + "~" + disclosure;
        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertTrue(result.verified());
        assertTrue(result.disclosedClaims().claims().containsKey("given_name"));
    }

    @Test
    void validate_es384Algorithm_isAccepted() throws Exception {
        ECKey p384Key = new ECKeyGenerator(Curve.P_384).generate();
        SdJwtVpHandler p384Handler = new SdJwtVpHandler(p384Key.toPublicJWK());
        when(trustedIssuers.isTrusted("did:x509:trusted")).thenReturn(true);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .issuer("did:x509:trusted")
            .build();
        JWSHeader header = new JWSHeader(JWSAlgorithm.ES384);
        SignedJWT jwt = new SignedJWT(header, claims);
        jwt.sign(new ECDSASigner(p384Key));
        String rawToken = jwt.serialize() + "~";

        SdJwtVpHandler.SdJwtVpToken token = p384Handler.parse(rawToken);
        VerificationResult result = p384Handler.validate(token, request, trustedIssuers);
        assertTrue(result.verified());
    }

    @Test
    void validate_rs256Algorithm_isRejected() throws Exception {
        // We simulate by creating a parsed token but inject a header with RS256
        // by crafting an invalid token — the algorithm check runs before signature check
        // To avoid parse issues, we rely on the fact that a token with dots but no ~ parses fine
        // Build a fake RS256-headed token using Nimbus
        com.nimbusds.jose.jwk.RSAKey rsaKey = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).generate();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer("did:x509:trusted").build();
        JWSHeader header = new JWSHeader(JWSAlgorithm.RS256);
        SignedJWT jwt = new SignedJWT(header, claims);
        jwt.sign(new com.nimbusds.jose.crypto.RSASSASigner(rsaKey));
        String rawToken = jwt.serialize() + "~";

        SdJwtVpHandler.SdJwtVpToken token = handler.parse(rawToken);
        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    // --- helpers ---

    private String buildSignedJwt(ECKey signingKey, String issuer, Date expiry) throws Exception {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
            .issuer(issuer)
            .claim("vct", "eu.europa.ec.eudi.pid.1");
        if (expiry != null) builder.expirationTime(expiry);
        JWSHeader header = new JWSHeader(JWSAlgorithm.ES256);
        SignedJWT jwt = new SignedJWT(header, builder.build());
        jwt.sign(new ECDSASigner(signingKey));
        return jwt.serialize();
    }
}
