package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.service.VerificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/v1/verifications")
public class VerificationController {

    private final VerificationService verificationService;

    public VerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PostMapping
    public ResponseEntity<InitiateVerificationResponse> initiateVerification(
            @RequestHeader("X-API-Key") String apiKey,
            @Valid @RequestBody InitiateVerificationRequest request) {

        var response = verificationService.initiateVerification(apiKey, request);
        return ResponseEntity
            .created(URI.create("/v1/verifications/" + response.sessionId()))
            .body(response);
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<VerificationStatusResponse> getVerificationStatus(
            @RequestHeader("X-API-Key") String apiKey,
            @PathVariable String sessionId) {

        return verificationService.getStatus(apiKey, sessionId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    // Request / Response records

    public record InitiateVerificationRequest(
        @NotBlank String webhookUrl,
        @NotNull List<String> requestedAttributes,
        String clientId
    ) {}

    public record InitiateVerificationResponse(
        String sessionId,
        String qrCodeUrl,
        String openid4vpUri,
        String expiresAt
    ) {}

    public record VerificationStatusResponse(
        String sessionId,
        String state,
        boolean verified,
        String failureReason,
        Object disclosedClaims,
        String completedAt
    ) {}
}
