package eu.eudi.verifier.core.credential;

import com.upokecenter.cbor.CBORObject;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenParseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MdocVpHandlerTest {

    private MdocVpHandler handler;
    private TrustedIssuerRegistry trustedIssuers;
    private VerificationRequest request;

    @BeforeEach
    void setUp() {
        handler = new MdocVpHandler();
        trustedIssuers = mock(TrustedIssuerRegistry.class);
        request = new VerificationRequest("tenant-1", "nonce-mdoc", "https://rp.example.com", null);
    }

    @Test
    void supportedFormat_isMDOC() {
        assertEquals(MdocVpHandler.CredentialFormat.MDOC_ISO_18013_5, handler.supportedFormat());
    }

    @Test
    void parse_invalidBase64_throwsVpTokenParseException() {
        assertThrows(VpTokenParseException.class, () ->
            handler.parse("!!!not-valid-base64!!!"));
    }

    @Test
    void parse_validBase64ButInvalidCbor_throwsVpTokenParseException() {
        // Valid base64 but not CBOR bytes
        String notCbor = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("this is not cbor".getBytes());
        assertThrows(VpTokenParseException.class, () ->
            handler.parse(notCbor));
    }

    @Test
    void parse_validCbor_returnsMdocVpToken() throws Exception {
        CBORObject cbor = CBORObject.NewMap();
        cbor.Add("docType", CBORObject.FromObject("eu.europa.ec.eudi.pid.1"));
        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);

        MdocVpHandler.MdocVpToken token = handler.parse(encoded);
        assertNotNull(token);
        assertNotNull(token.cborObject());
        assertEquals(encoded, token.rawToken());
    }

    @Test
    void validate_missingDocType_returnsSignatureInvalid() throws Exception {
        CBORObject cbor = CBORObject.NewMap(); // no docType key
        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);
        MdocVpHandler.MdocVpToken token = handler.parse(encoded);

        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void validate_missingIssuerSigned_returnsSignatureInvalid() throws Exception {
        CBORObject cbor = CBORObject.NewMap();
        cbor.Add("docType", CBORObject.FromObject("eu.europa.ec.eudi.pid.1"));
        // no issuerSigned
        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);
        MdocVpHandler.MdocVpToken token = handler.parse(encoded);

        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void validate_missingIssuerAuth_returnsSignatureInvalid() throws Exception {
        CBORObject issuerSigned = CBORObject.NewMap();
        // no issuerAuth key in issuerSigned
        CBORObject cbor = CBORObject.NewMap();
        cbor.Add("docType", CBORObject.FromObject("eu.europa.ec.eudi.pid.1"));
        cbor.Add("issuerSigned", issuerSigned);
        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);
        MdocVpHandler.MdocVpToken token = handler.parse(encoded);

        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    @Test
    void validate_withIssuerAuthButNoNamespaces_returnsSuccessWithEmptyClaims() throws Exception {
        CBORObject issuerSigned = CBORObject.NewMap();
        issuerSigned.Add("issuerAuth", CBORObject.NewArray()); // minimal issuerAuth
        // no nameSpaces

        CBORObject cbor = CBORObject.NewMap();
        cbor.Add("docType", CBORObject.FromObject("eu.europa.ec.eudi.pid.1"));
        cbor.Add("issuerSigned", issuerSigned);
        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);
        MdocVpHandler.MdocVpToken token = handler.parse(encoded);

        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertTrue(result.verified());
        assertTrue(result.disclosedClaims().claims().isEmpty());
        assertEquals("eu.europa.ec.eudi.pid.1", result.disclosedClaims().credentialType());
        assertEquals("mdoc-issuer", result.disclosedClaims().issuer());
    }

    @Test
    void validate_withNamespaceItems_extractsClaims() throws Exception {
        // Build a namespace item: bstr-encoded CBOR map with elementIdentifier + elementValue
        CBORObject nsItem = CBORObject.NewMap();
        nsItem.Add("elementIdentifier", CBORObject.FromObject("given_name"));
        nsItem.Add("elementValue", CBORObject.FromObject("Alice"));
        byte[] nsItemBytes = nsItem.EncodeToBytes();

        CBORObject nsItemArray = CBORObject.NewArray();
        nsItemArray.Add(CBORObject.FromObject(nsItemBytes)); // byte array → bstr

        CBORObject nameSpaces = CBORObject.NewMap();
        nameSpaces.Add("eu.europa.ec.eudi.pid.1", nsItemArray);

        CBORObject issuerSigned = CBORObject.NewMap();
        issuerSigned.Add("issuerAuth", CBORObject.NewArray());
        issuerSigned.Add("nameSpaces", nameSpaces);

        CBORObject cbor = CBORObject.NewMap();
        cbor.Add("docType", CBORObject.FromObject("eu.europa.ec.eudi.pid.1"));
        cbor.Add("issuerSigned", issuerSigned);

        byte[] cborBytes = cbor.EncodeToBytes();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);
        MdocVpHandler.MdocVpToken token = handler.parse(encoded);

        VerificationResult result = handler.validate(token, request, trustedIssuers);
        assertTrue(result.verified());
        assertTrue(result.disclosedClaims().claims().containsKey("given_name"));
    }
}
