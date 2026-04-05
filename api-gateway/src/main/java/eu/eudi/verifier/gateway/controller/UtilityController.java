package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.model.*;
import eu.eudi.verifier.gateway.service.UtilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Utility API", description = "Credential validation and processing utilities")
@RestController
@RequestMapping("/utilities")
public class UtilityController {

    private final UtilityService utilityService;

    public UtilityController(UtilityService utilityService) {
        this.utilityService = utilityService;
    }

    @Operation(summary = "Validate an MSO MDoc DeviceResponse",
               description = "Validates an MSO MDoc DeviceResponse. Verifies the provided value is a DeviceResponse " +
                   "encoded using Base64 URL-Safe encoding. For each contained Document verifies: ValidityInfo, " +
                   "document type, IssuerSigned item digests, and issuer trust via configured X5C chain.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(implementation = MsoMdocDocument[].class))),
        @ApiResponse(responseCode = "400", description = "Bad request",
            content = @Content(schema = @Schema(oneOf = {
                MsoMdocValidationFailure.DecodingFailure.class,
                MsoMdocValidationFailure.StatusFailure.class,
                MsoMdocValidationFailure.DocumentValidationFailure.class,
                MsoMdocValidationFailure.InvalidIssuerChainFailure.class
            }))),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @PostMapping(path = "/validations/msoMdoc/deviceResponse",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<List<MsoMdocDocument>> validateMsoMdocDeviceResponse(
            @Parameter(description = "Base64 URL-safe encoded DeviceResponse", required = true)
            @RequestParam("device_response") String deviceResponse,
            @Parameter(description = "PEM encoded X509 certificate chain of a trusted VC Issuer")
            @RequestParam(name = "issuer_chain", required = false) String issuerChain) {

        var result = utilityService.validateMsoMdocDeviceResponse(deviceResponse, issuerChain);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Validate an SD-JWT Verifiable Credential",
               description = "Validates an SD-JWT Verifiable Credential. Verifies the provided value: " +
                   "is an SD-JWT-VC serialized using compact serialization, is signed by a trusted Issuer " +
                   "(checked against a configured X5C chain), and contains a valid KeyBinding JWT.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(description = "The payload of the processed SD-JWT-VC including all disclosed claims"))),
        @ApiResponse(responseCode = "400", description = "Bad request",
            content = @Content(schema = @Schema(implementation = SdJwtVcValidationError[].class))),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @PostMapping(path = "/validations/sdJwtVc",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Map<String, Object>> validateSdJwtVc(
            @Parameter(description = "SD-JWT VC in compact serialization", required = true)
            @RequestParam("sd_jwt_vc") String sdJwtVc,
            @Parameter(description = "Expected nonce of the KeyBinding JWT", required = true)
            @RequestParam String nonce,
            @Parameter(description = "PEM encoded X509 certificate chain of a trusted VC Issuer")
            @RequestParam(name = "issuer_chain", required = false) String issuerChain) {

        var result = utilityService.validateSdJwtVc(sdJwtVc, nonce, issuerChain);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Process an SD-JWT Verifiable Credential payload",
               description = "Processes the payload of an SD-JWT Verifiable Credential, applying all disclosures.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(description = "The payload of the processed SD-JWT-VC including all disclosed claims"))),
        @ApiResponse(responseCode = "400", description = "Bad request", content = @Content),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @PostMapping(path = "/process/sdJwtVc",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Map<String, Object>> processSdJwtVc(
            @Parameter(description = "SD-JWT VC in compact serialization", required = true)
            @RequestParam("sd_jwt_vc") String sdJwtVc) {

        var result = utilityService.processSdJwtVc(sdJwtVc);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get configured attestation classifications",
               description = "Get available attestation classifications.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(implementation = AttestationClassifications.class))),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @GetMapping("/attestationClassifications")
    public ResponseEntity<AttestationClassifications> getAttestationClassifications() {
        return ResponseEntity.ok(utilityService.getAttestationClassifications());
    }
}
