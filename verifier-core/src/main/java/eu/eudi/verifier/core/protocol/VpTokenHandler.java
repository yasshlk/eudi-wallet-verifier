package eu.eudi.verifier.core.protocol;

import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;

/**
 * Dispatch interface for VP token format handlers.
 * Each credential format (SD-JWT VC, mDoc, JSON-LD VC) has its own implementation.
 *
 * @param <T> the parsed token type specific to this handler
 */
public interface VpTokenHandler<T> {

    /**
     * Returns the credential format this handler supports.
     * Used by the dispatch table to route tokens.
     */
    CredentialFormat supportedFormat();

    /**
     * Returns the HTTP Content-Type media type this handler supports.
     * Used as the primary format detection signal when available.
     * Example: "application/sd-jwt" or "application/mdoc"
     */
    String supportedMediaType();

    /**
     * Parse the raw VP token string into a typed representation.
     * Throws VpTokenParseException if the token cannot be parsed.
     */
    T parse(String rawVpToken) throws VpTokenParseException;

    /**
     * Validate the parsed token against the verification request.
     * Checks signature, nonce, expiry, issuer trust, and attribute disclosure.
     */
    VerificationResult validate(
        T parsedToken,
        VerificationRequest request,
        TrustedIssuerRegistry trustedIssuers
    );

    enum CredentialFormat {
        SD_JWT_VC,
        MDOC_ISO_18013_5,
        JSON_LD_VC
    }
}
