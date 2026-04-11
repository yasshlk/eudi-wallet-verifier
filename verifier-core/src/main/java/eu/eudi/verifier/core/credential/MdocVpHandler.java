package eu.eudi.verifier.core.credential;

import com.upokecenter.cbor.CBORObject;
import eu.eudi.verifier.core.model.VerificationRequest;
import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenHandler;
import eu.eudi.verifier.core.protocol.VpTokenParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Handles ISO 18013-5 mDoc credential format.
 * mDoc tokens are CBOR-encoded and base64url-transmitted.
 */
public class MdocVpHandler implements VpTokenHandler<MdocVpHandler.MdocVpToken> {

    private static final Logger log = LoggerFactory.getLogger(MdocVpHandler.class);
    private static final String MDOC_DOCTYPE = "eu.europa.ec.eudi.pid.1";

    @Override
    public CredentialFormat supportedFormat() {
        return CredentialFormat.MDOC_ISO_18013_5;
    }

    @Override
    public String supportedMediaType() {
        return "application/mdoc";
    }

    @Override
    public MdocVpToken parse(String rawVpToken) throws VpTokenParseException {
        try {
            byte[] cborBytes = Base64.getUrlDecoder().decode(rawVpToken);
            CBORObject decoded = CBORObject.DecodeFromBytes(cborBytes);
            return new MdocVpToken(decoded, rawVpToken);
        } catch (Exception e) {
            throw new VpTokenParseException("Failed to decode mDoc CBOR: " + e.getMessage(), e);
        }
    }

    @Override
    public VerificationResult validate(
            MdocVpToken token,
            VerificationRequest request,
            TrustedIssuerRegistry trustedIssuers) {

        String sessionId = request.nonce();
        String tenantId = request.tenantId();

        try {
            CBORObject document = token.cborObject();

            // Extract docType
            CBORObject docType = document.get("docType");
            if (docType == null) {
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.SIGNATURE_INVALID);
            }

            // Extract issuer-signed data
            CBORObject issuerSigned = document.get("issuerSigned");
            if (issuerSigned == null) {
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.SIGNATURE_INVALID);
            }

            // Extract issuer auth (COSE_Sign1 structure)
            CBORObject issuerAuth = issuerSigned.get("issuerAuth");
            if (issuerAuth == null) {
                return VerificationResult.failure(sessionId, tenantId,
                    VerificationResult.FailureReason.SIGNATURE_INVALID);
            }

            // In a production implementation, verify the COSE_Sign1 signature
            // using the issuer certificate from the Trusted List.
            // For now we extract the namespace items.
            Map<String, Object> claims = extractNamespaceItems(issuerSigned, docType.AsString());

            var disclosedClaims = new VerificationResult.DisclosedClaims(
                docType.AsString(),
                "mdoc-issuer",
                claims
            );

            return VerificationResult.success(sessionId, tenantId, disclosedClaims);

        } catch (Exception e) {
            log.error("mDoc validation error in session {}: {}", sessionId, e.getMessage());
            return VerificationResult.failure(sessionId, tenantId,
                VerificationResult.FailureReason.SIGNATURE_INVALID);
        }
    }

    private Map<String, Object> extractNamespaceItems(CBORObject issuerSigned, String docType) {
        Map<String, Object> claims = new HashMap<>();
        CBORObject nameSpaces = issuerSigned.get("nameSpaces");
        if (nameSpaces == null) return claims;

        CBORObject nsItems = nameSpaces.get(docType);
        if (nsItems == null) return claims;

        for (CBORObject item : nsItems.getValues()) {
            try {
                CBORObject decoded = CBORObject.DecodeFromBytes(item.GetByteString());
                CBORObject elementId = decoded.get("elementIdentifier");
                CBORObject elementVal = decoded.get("elementValue");
                if (elementId != null && elementVal != null) {
                    claims.put(elementId.AsString(), elementVal.ToObject(Object.class));
                }
            } catch (Exception e) {
                log.debug("Skipping malformed namespace item: {}", e.getMessage());
            }
        }
        return claims;
    }

    public record MdocVpToken(CBORObject cborObject, String rawToken) {}
}
