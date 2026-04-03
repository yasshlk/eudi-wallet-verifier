package eu.eudi.verifier.core.protocol;

import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import org.junit.jupiter.api.Test;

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
