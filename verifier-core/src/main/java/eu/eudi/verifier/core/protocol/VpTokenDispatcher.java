package eu.eudi.verifier.core.protocol;

import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Routes VP tokens to the correct VpTokenHandler based on the detected format.
 * Maintains a dispatch table built at construction time.
 */
public class VpTokenDispatcher {

    private static final Logger log = LoggerFactory.getLogger(VpTokenDispatcher.class);

    private final Map<VpTokenHandler.CredentialFormat, VpTokenHandler<?>> handlers;
    private final TrustedIssuerRegistry trustedIssuers;

    public VpTokenDispatcher(
            List<VpTokenHandler<?>> handlers,
            TrustedIssuerRegistry trustedIssuers) {
        this.handlers = handlers.stream()
            .collect(Collectors.toMap(
                VpTokenHandler::supportedFormat,
                Function.identity()
            ));
        this.trustedIssuers = trustedIssuers;
    }

    public VerificationResult dispatch(
            String rawVpToken,
            VerificationRequest request) {

        var format = detectFormat(rawVpToken);
        var handler = handlers.get(format);

        if (handler == null) {
            log.warn("No handler for format {} in session {}", format, request.nonce());
            return VerificationResult.failure(
                request.nonce(), request.tenantId(),
                VerificationResult.FailureReason.UNSUPPORTED_FORMAT
            );
        }

        return dispatchTyped(rawVpToken, request, handler);
    }

    @SuppressWarnings("unchecked")
    private <T> VerificationResult dispatchTyped(
            String rawVpToken,
            VerificationRequest request,
            VpTokenHandler<T> handler) {
        try {
            T parsed = handler.parse(rawVpToken);
            return handler.validate(parsed, request, trustedIssuers);
        } catch (VpTokenParseException e) {
            log.warn("VP token parse failed in session {}: {}", request.nonce(), e.getMessage());
            return VerificationResult.failure(
                request.nonce(), request.tenantId(),
                VerificationResult.FailureReason.SIGNATURE_INVALID
            );
        }
    }

    /**
     * Detect credential format from raw token.
     * SD-JWT VC uses '~' as delimiter. mDoc starts with CBOR (hex or base64).
     * Default to SD-JWT for JWS-like tokens (contains dots).
     */
    private VpTokenHandler.CredentialFormat detectFormat(String rawVpToken) {
        if (rawVpToken.contains("~")) {
            return VpTokenHandler.CredentialFormat.SD_JWT_VC;
        }
        if (rawVpToken.startsWith("o2") || rawVpToken.startsWith("pA")) {
            return VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5;
        }
        return VpTokenHandler.CredentialFormat.SD_JWT_VC;
    }
}
