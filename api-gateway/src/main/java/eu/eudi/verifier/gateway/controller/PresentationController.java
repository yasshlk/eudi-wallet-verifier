package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.model.*;
import eu.eudi.verifier.gateway.service.PresentationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Verifier API", description = "OpenID4VP credential verification endpoints")
@SecurityRequirement(name = "ApiKeyAuth")
@RestController
@RequestMapping("/ui/presentations")
public class PresentationController {

    private final PresentationService presentationService;

    public PresentationController(PresentationService presentationService) {
        this.presentationService = presentationService;
    }

    @Operation(summary = "Initialize a new Transaction",
               description = "Creates an OpenID4VP authorization request. Returns either an inline request (by_value) or a request_uri (by_reference).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            headers = @Header(name = "Transaction-Id", description = "Unique identifier of the initialized Transaction", schema = @Schema(type = "string")),
            content = {
                @Content(mediaType = "application/json", schema = @Schema(oneOf = {
                    TransactionResponse.TransactionByValue.class,
                    TransactionResponse.TransactionByReference.class
                })),
                @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary"))
            }),
        @ApiResponse(responseCode = "400", description = "Bad request",
            content = @Content(schema = @Schema(implementation = InitTransactionError.class))),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @PostMapping(produces = {"application/json", "image/png"})
    public ResponseEntity<TransactionResponse> initializeTransaction(
            @Parameter(description = "Tenant API key", required = true)
            @RequestHeader("X-API-Key") String apiKey,
            @Valid @RequestBody InitTransaction request) {

        var response = presentationService.initializeTransaction(apiKey, request);
        return ResponseEntity.ok()
            .header("Transaction-Id", response.transactionId())
            .body(response);
    }

    @Operation(summary = "Initialize a new Transaction (v2)",
               description = "Same as v1 but response includes the authorization_request_uri for the wallet.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            headers = {
                @Header(name = "Transaction-Id", description = "Unique identifier of the initialized Transaction", schema = @Schema(type = "string")),
                @Header(name = "Authorization-Request-Uri", description = "The Authorization Request URI to pass to the Wallet", schema = @Schema(type = "string"))
            },
            content = {
                @Content(mediaType = "application/json", schema = @Schema(oneOf = {
                    TransactionResponseV2.TransactionByValueV2.class,
                    TransactionResponseV2.TransactionByReferenceV2.class
                })),
                @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary"))
            }),
        @ApiResponse(responseCode = "400", description = "Bad request",
            content = @Content(schema = @Schema(implementation = InitTransactionError.class))),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @PostMapping(path = "/v2", produces = {"application/json", "image/png"})
    public ResponseEntity<TransactionResponseV2> initializeTransactionV2(
            @Parameter(description = "Tenant API key", required = true)
            @RequestHeader("X-API-Key") String apiKey,
            @Valid @RequestBody InitTransaction request) {

        var response = presentationService.initializeTransactionV2(apiKey, request);
        return ResponseEntity.ok()
            .header("Transaction-Id", response.transactionId())
            .header("Authorization-Request-Uri", response.authorizationRequestUri())
            .body(response);
    }

    @Operation(summary = "Get Wallet response",
               description = "Gets the response of a Wallet to a Transaction.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(oneOf = {
                WalletResponse.VpTokenWalletResponse.class,
                WalletResponse.ErrorWalletResponse.class
            }))),
        @ApiResponse(responseCode = "400", description = "Bad request", content = @Content),
        @ApiResponse(responseCode = "404", description = "Not found", content = @Content),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @GetMapping("/{transactionId}")
    public ResponseEntity<WalletResponse> getWalletResponse(
            @Parameter(description = "Tenant API key", required = true)
            @RequestHeader("X-API-Key") String apiKey,
            @Parameter(description = "The unique identifier of the Transaction", required = true)
            @PathVariable String transactionId,
            @Parameter(description = "Response code generated in case of 'same device' scenario")
            @RequestParam(name = "response_code", required = false) String responseCode) {

        return presentationService.getWalletResponse(apiKey, transactionId, responseCode)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Get transaction events",
               description = "Gets transaction events logs.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ok",
            content = @Content(schema = @Schema(implementation = PresentationEvents.class))),
        @ApiResponse(responseCode = "400", description = "Bad request", content = @Content),
        @ApiResponse(responseCode = "404", description = "Not found", content = @Content),
        @ApiResponse(responseCode = "500", description = "Server error", content = @Content)
    })
    @GetMapping("/{transactionId}/events")
    public ResponseEntity<PresentationEvents> getPresentationEvents(
            @Parameter(description = "Tenant API key", required = true)
            @RequestHeader("X-API-Key") String apiKey,
            @Parameter(description = "The unique identifier of the Transaction", required = true)
            @PathVariable String transactionId) {

        return presentationService.getPresentationEvents(apiKey, transactionId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
}
