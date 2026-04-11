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
 *
 * Format detection uses a two-signal strategy:
 * 1. Content-Type media type hint (authoritative when provided)
 * 2. Token structure heuristics (tilde delimiter for SD-JWT, CBOR magic bytes for mDoc)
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
        return dispatch(rawVpToken, request, null);
    }

    public VerificationResult dispatch(
            String rawVpToken,
            VerificationRequest request,
            String mediaTypeHint) {

        var format = detectFormat(rawVpToken, mediaTypeHint);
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
     * Two-signal format detection.
     * Signal 1: Content-Type hint is authoritative when present.
     * Signal 2: Token structure heuristics when no hint is available.
     */
    private VpTokenHandler.CredentialFormat detectFormat(String rawVpToken, String mediaTypeHint) {
        if (mediaTypeHint != null) {
            return switch (mediaTypeHint.toLowerCase()) {
                case "application/sd-jwt" -> VpTokenHandler.CredentialFormat.SD_JWT_VC;
                case "application/mdoc", "application/vnd.iso.18013.5.1.mdoc" ->
                    VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5;
                default -> detectFromToken(rawVpToken);
            };
        }
        return detectFromToken(rawVpToken);
    }

    /**
     * Heuristic detection from token content alone.
     * SD-JWT: contains "~" AND first segment has exactly 3 dot-separated parts.
     * mDoc: base64url-decodes to CBOR map or CBOR-tagged bytes.
     * Default: SD-JWT VC with a WARN log.
     */
    private VpTokenHandler.CredentialFormat detectFromToken(String rawVpToken) {
        if (rawVpToken.contains("~")) {
            String beforeTilde = rawVpToken.substring(0, rawVpToken.indexOf("~"));
            if (beforeTilde.split("\\.", -1).length == 3) {
                return VpTokenHandler.CredentialFormat.SD_JWT_VC;
            }
        }

        try {
            byte[] decoded = java.util.Base64.getUrlDecoder().decode(rawVpToken);
            if (decoded.length > 0) {
                int firstByte = decoded[0] & 0xFF;
                if (firstByte >= 0xA0 && firstByte <= 0xBF) {
                    return VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5;
                }
                if (decoded.length >= 3
                        && decoded[0] == (byte) 0xD9
                        && decoded[1] == (byte) 0xD9
                        && decoded[2] == (byte) 0xF7) {
                    return VpTokenHandler.CredentialFormat.MDOC_ISO_18013_5;
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Not base64url — fall through to default
        }

        log.warn("Could not determine VP token format reliably, defaulting to SD_JWT_VC");
        return VpTokenHandler.CredentialFormat.SD_JWT_VC;
    }
}
