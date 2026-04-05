package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class UtilityService {

    private static final Logger log = LoggerFactory.getLogger(UtilityService.class);

    public List<MsoMdocDocument> validateMsoMdocDeviceResponse(String deviceResponse, String issuerChain) {
        log.info("Validating MSO MDoc DeviceResponse (length={})", deviceResponse.length());

        // TODO: Delegate to verifier-core MdocVpHandler
        // 1. Base64URL decode deviceResponse
        // 2. Parse CBOR DeviceResponse
        // 3. For each Document: verify ValidityInfo, docType, IssuerSigned digests, issuer trust
        // 4. If issuerChain provided, use it for trust verification
        throw new UnsupportedOperationException("MSO MDoc validation not yet implemented");
    }

    public Map<String, Object> validateSdJwtVc(String sdJwtVc, String nonce, String issuerChain) {
        log.info("Validating SD-JWT VC (length={})", sdJwtVc.length());

        // TODO: Delegate to verifier-core SdJwtVpHandler
        // 1. Parse SD-JWT-VC compact serialization
        // 2. Verify issuer signature (check against issuerChain or configured trust)
        // 3. Verify KeyBinding JWT (audience = this verifier, nonce = provided nonce)
        // 4. Return processed payload with all disclosed claims
        throw new UnsupportedOperationException("SD-JWT VC validation not yet implemented");
    }

    public Map<String, Object> processSdJwtVc(String sdJwtVc) {
        log.info("Processing SD-JWT VC payload (length={})", sdJwtVc.length());

        // TODO: Parse SD-JWT-VC, apply disclosures, return full payload
        throw new UnsupportedOperationException("SD-JWT VC processing not yet implemented");
    }

    public AttestationClassifications getAttestationClassifications() {
        // TODO: Load from configuration / database
        return new AttestationClassifications(
            new AttestationIdentifiers(List.of(), List.of()),
            new AttestationIdentifiers(List.of(), List.of()),
            new AttestationIdentifiers(List.of(), List.of()),
            List.of()
        );
    }
}
