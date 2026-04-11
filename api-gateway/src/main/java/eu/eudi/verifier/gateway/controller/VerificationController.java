package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.SessionExpiredException;
import eu.eudi.verifier.gateway.service.SessionNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Endpoints under {@code /v1/verifications} — used by the wallet (unauthenticated)
 * and by verifiers to retrieve results.
 *
 * <p>No API key required here: the wallet posts directly to the response endpoint.
 * Tenant context is derived from the session record stored in the DB.
 */
@Tag(name = "Verification Callback", description = "Wallet VP token response endpoints")
@RestController
@RequestMapping("/v1/verifications")
public class VerificationController {

    private final PresentationService presentationService;

    public VerificationController(PresentationService presentationService) {
        this.presentationService = presentationService;
    }

    /**
     * Receives the wallet's VP token (direct_post response_mode).
     *
     * <p>Called by the wallet — no API key. The wallet posts the vp_token and
     * presentation_submission as form parameters per OpenID4VP §6.2.
     */
    @Operation(
        summary = "Wallet VP token response",
        description = "Receives the VP token from the wallet (OpenID4VP direct_post response_mode). "
            + "No API key required — called directly by the wallet.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "VP token verified successfully"),
        @ApiResponse(responseCode = "404", description = "Session not found", content = @Content),
        @ApiResponse(responseCode = "410", description = "Session expired", content = @Content)
    })
    @PostMapping(
        path = "/{transactionId}/response",
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> walletResponse(
            @Parameter(description = "Transaction ID from the authorization request", required = true)
            @PathVariable String transactionId,
            @RequestParam("vp_token") String vpToken,
            @RequestParam(value = "presentation_submission", required = false)
            String presentationSubmission) {

        try {
            VerificationResult result = presentationService.walletResponseCallback(
                transactionId, vpToken, presentationSubmission);
            return ResponseEntity.ok(result);
        } catch (SessionNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (SessionExpiredException e) {
            return ResponseEntity.status(410)
                .body(Map.of("error", "SESSION_EXPIRED", "message", e.getMessage()));
        }
    }
}
