package eu.eudi.verifier.core.protocol;

import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class VpTokenDispatcherTest {

    private final TrustedIssuerRegistry trustedIssuers = mock(TrustedIssuerRegistry.class);

    @Test
    void dispatchesToSdJwtHandler_whenTokenContainsTilde() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.SD_JWT_VC);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-abc", "https://example.com", null);

        dispatcher.dispatch("header.payload.sig~disclosure1~", request);

        verify(mockHandler).parse("header.payload.sig~disclosure1~");
    }

    @Test
    void returnsUnsupportedFormat_whenNoHandlerRegistered() {
        var dispatcher = new VpTokenDispatcher(List.of(), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-abc", "https://example.com", null);

        VerificationResult result = dispatcher.dispatch("header.payload.sig~", request);

        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.UNSUPPORTED_FORMAT, result.failureReason());
    }

    @Test
    void returnsSignatureInvalid_whenParseThrows() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.SD_JWT_VC);
        when(mockHandler.parse(anyString())).thenThrow(new VpTokenParseException("bad token"));
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-abc", "https://example.com", null);

        VerificationResult result = dispatcher.dispatch("header.payload.sig~", request);

        assertFalse(result.verified());
        assertEquals(VerificationResult.FailureReason.SIGNATURE_INVALID, result.failureReason());
    }

    // ---- Format detection tests ----

    @Test
    void detectFormat_sdJwtMediaTypeHint_routesToSdJwtHandler() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.SD_JWT_VC);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-1", "https://example.com", null);

        dispatcher.dispatch("some.token.value", request, "application/sd-jwt");

        verify(mockHandler).parse("some.token.value");
    }

    @Test
    void detectFormat_mdocMediaTypeHint_routesToMdocHandler() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-2", "https://example.com", null);

        dispatcher.dispatch("somerawtoken", request, "application/mdoc");

        verify(mockHandler).parse("somerawtoken");
    }

    @Test
    void detectFormat_tildeWithThreeDotParts_detectsSdJwt() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.SD_JWT_VC);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-3", "https://example.com", null);

        // No media type hint — token has tilde and 3 dot-separated parts before it
        dispatcher.dispatch("header.payload.sig~disclosure1~", request, null);

        verify(mockHandler).parse("header.payload.sig~disclosure1~");
    }

    @Test
    void detectFormat_cborMapBytes_detectsMdoc() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-4", "https://example.com", null);

        // CBOR map first byte: 0xA0 — base64url-encode it
        byte[] cborBytes = new byte[]{(byte) 0xA0, 0x01, 0x02};
        String base64UrlToken = Base64.getUrlEncoder().withoutPadding().encodeToString(cborBytes);

        dispatcher.dispatch(base64UrlToken, request, null);

        verify(mockHandler).parse(base64UrlToken);
    }

    @Test
    void detectFormat_unknownToken_defaultsToSdJwt() throws VpTokenParseException {
        var mockHandler = mockHandler(VpTokenHandler.CredentialFormat.SD_JWT_VC);
        var dispatcher = new VpTokenDispatcher(List.of(mockHandler), trustedIssuers);
        var request = new VerificationRequest("tenant-1", "nonce-5", "https://example.com", null);

        // Token that doesn't match any heuristic (not base64url, no tilde)
        dispatcher.dispatch("????unknownformat????", request, null);

        verify(mockHandler).parse("????unknownformat????");
    }

    @SuppressWarnings("unchecked")
    private VpTokenHandler<Object> mockHandler(VpTokenHandler.CredentialFormat format) throws VpTokenParseException {
        VpTokenHandler<Object> handler = mock(VpTokenHandler.class);
        when(handler.supportedFormat()).thenReturn(format);
        when(handler.parse(anyString())).thenReturn(new Object());
        when(handler.validate(any(), any(), any())).thenReturn(
            VerificationResult.success("session-1", "tenant-1",
                new VerificationResult.DisclosedClaims("eu.europa.ec.eudi.pid.1", "issuer", java.util.Map.of()))
        );
        return handler;
    }
}
