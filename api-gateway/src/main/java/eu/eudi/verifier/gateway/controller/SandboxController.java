/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.core.model.VerificationResult;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.MetricsService;
import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.SessionNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Sandbox simulation endpoint for integration testing.
 *
 * <p>Requires a SANDBOX API key ({@code sk_test_*} prefix).
 * Returns 403 if the current request context is PRODUCTION.
 *
 * <p>Sandbox verifications never consume quota and use synthetic data only —
 * no real credential is processed or stored.
 *
 * <pre>
 * POST /v1/sandbox/simulate/{sessionId}?scenario=success|expired|tampered|timeout
 * </pre>
 */
@Tag(name = "Sandbox", description = "Test simulation endpoints — SANDBOX API keys only")
@RestController
@RequestMapping("/v1/sandbox")
public class SandboxController {

    private static final Logger log = LoggerFactory.getLogger(SandboxController.class);

    /** Fixed synthetic VP payload — fake data, GDPR-safe. */
    private static final String SYNTHETIC_VP_TOKEN =
        "{\"given_name\":\"Jean\",\"family_name\":\"Dupont\","
        + "\"birth_date\":\"1990-01-15\",\"nationality\":\"FR\","
        + "\"age_over_18\":true,\"_synthetic\":true}";

    /** Deliberately malformed VP token used for tampered scenario. */
    private static final String TAMPERED_VP_TOKEN =
        "{\"given_name\":\"Eve\",\"_nonce\":\"wrong-nonce-intentionally\","
        + "\"_synthetic\":true,\"_tampered\":true}";

    private static final String AUDIT_KEY_FALLBACK = "dev-audit-key-change-in-production";

    private final PresentationService presentationService;
    private final MetricsService metricsService;
    private final JdbcTemplate jdbc;

    public SandboxController(PresentationService presentationService, MetricsService metricsService, JdbcTemplate jdbc) {
        this.presentationService = presentationService;
        this.metricsService = metricsService;
        this.jdbc = jdbc;
    }

    /**
     * Simulate a wallet response for a sandbox session.
     *
     * @param sessionId the existing PENDING verification session
     * @param scenario  one of: {@code success}, {@code expired}, {@code tampered}, {@code timeout}
     */
    @Operation(
        summary = "Simulate a wallet response",
        description = "Triggers a synthetic wallet response against an existing PENDING sandbox session. "
            + "Requires a sk_test_ API key. Returns 403 for PRODUCTION keys.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Simulation complete — success scenario"),
        @ApiResponse(responseCode = "403", description = "PRODUCTION key — sandbox only", content = @Content),
        @ApiResponse(responseCode = "404", description = "Session not found", content = @Content),
        @ApiResponse(responseCode = "408", description = "Timeout simulated", content = @Content),
        @ApiResponse(responseCode = "410", description = "Session marked as expired", content = @Content),
        @ApiResponse(responseCode = "422", description = "Tampered VP token rejected", content = @Content)
    })
    @PostMapping(
        path = "/simulate/{sessionId}",
        produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> simulate(
            @Parameter(description = "Verification session ID to simulate against", required = true)
            @PathVariable String sessionId,
            @Parameter(description = "Scenario: success | expired | tampered | timeout", required = true)
            @RequestParam String scenario) {

        // ── 1. SANDBOX guard ──────────────────────────────────────────────────
        if (!TenantContext.isSandbox()) {
            log.warn("Sandbox simulate rejected — PRODUCTION key used: sessionId={}", sessionId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", "SANDBOX_ONLY",
                             "message", "This endpoint requires a sk_test_ API key"));
        }

        // ── 2. Resolve tenant from thread-local (set by ApiKeyResolver) ───────
        String tenantId = TenantContext.getCurrentTenantId();

        log.info("Sandbox simulate: sessionId={} scenario={} tenant={}", sessionId, scenario, tenantId);

        String normalizedScenario = scenario.toLowerCase();
        if (List.of("success", "expired", "tampered", "timeout").contains(normalizedScenario)) {
            metricsService.recordSandboxSimulate(normalizedScenario);
        }

        return switch (normalizedScenario) {
            case "success"  -> simulateSuccess(sessionId, tenantId);
            case "expired"  -> simulateExpired(sessionId, tenantId);
            case "tampered" -> simulateTampered(sessionId, tenantId);
            case "timeout"  -> simulateTimeout(sessionId, tenantId);
            default -> {
                // Not a known scenario — undo the metric increment would be complex,
                // so we only record for known scenarios (guarded above).
                yield ResponseEntity.badRequest()
                    .body(Map.of("error", "INVALID_SCENARIO",
                                 "message", "scenario must be one of: success, expired, tampered, timeout"));
            }
        };
    }

    // ── Scenario implementations ───────────────────────────────────────────────

    private ResponseEntity<?> simulateSuccess(String sessionId, String tenantId) {
        try {
            VerificationResult result = presentationService.walletResponseCallback(
                sessionId, SYNTHETIC_VP_TOKEN, null);
            writeAuditLog(tenantId, sessionId, "sandbox_simulation", "success");
            log.info("Sandbox success simulation complete: sessionId={} verified={}", sessionId, result.verified());
            return ResponseEntity.ok(Map.of("scenario", "success", "result", result));
        } catch (SessionNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "SESSION_NOT_FOUND", "message", e.getMessage()));
        } catch (Exception e) {
            log.warn("Sandbox success simulation error: sessionId={} error={}", sessionId, e.getMessage());
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "SIMULATION_ERROR", "message", e.getMessage()));
        }
    }

    private ResponseEntity<?> simulateExpired(String sessionId, String tenantId) {
        // Force-expire the session by back-dating expires_at
        int updated = jdbc.update(
            """
            UPDATE verification_sessions
            SET state = 'expired', expires_at = NOW() - INTERVAL '1 second'
            WHERE id = ?::uuid
            """,
            sessionId);

        if (updated == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "SESSION_NOT_FOUND",
                             "message", "Session not found: " + sessionId));
        }

        writeAuditLog(tenantId, sessionId, "sandbox_simulation", "expired");
        log.info("Sandbox expired simulation: sessionId={}", sessionId);
        return ResponseEntity.status(HttpStatus.GONE)
            .body(Map.of("error", "SESSION_EXPIRED",
                         "message", "Session has been force-expired by sandbox simulation"));
    }

    private ResponseEntity<?> simulateTampered(String sessionId, String tenantId) {
        try {
            // Pass a deliberately wrong vp_token to trigger nonce/signature failure
            presentationService.walletResponseCallback(sessionId, TAMPERED_VP_TOKEN, null);
            // If the dispatcher does not throw (stub), return 422 anyway with TAMPERED
            writeAuditLog(tenantId, sessionId, "sandbox_simulation", "tampered");
            return ResponseEntity.unprocessableEntity()
                .body(Map.of("error", "TAMPERED",
                             "message", "VP token contained mismatched nonce — tampered payload rejected"));
        } catch (SessionNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "SESSION_NOT_FOUND", "message", e.getMessage()));
        } catch (Exception e) {
            // Validation errors are expected here — return 422 TAMPERED
            writeAuditLog(tenantId, sessionId, "sandbox_simulation", "tampered");
            log.info("Sandbox tampered simulation rejected (expected): sessionId={} reason={}",
                sessionId, e.getMessage());
            return ResponseEntity.unprocessableEntity()
                .body(Map.of("error", "TAMPERED",
                             "message", "VP token rejected: " + e.getMessage()));
        }
    }

    private ResponseEntity<?> simulateTimeout(String sessionId, String tenantId) {
        try {
            Thread.sleep(5_000);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        writeAuditLog(tenantId, sessionId, "sandbox_simulation", "timeout");
        log.info("Sandbox timeout simulation complete: sessionId={}", sessionId);
        return ResponseEntity.status(HttpStatus.REQUEST_TIMEOUT)
            .body(Map.of("error", "TIMEOUT_SIMULATED",
                         "message", "Wallet response timed out after 5 seconds (simulated)"));
    }

    // ── Audit log ──────────────────────────────────────────────────────────────

    private void writeAuditLog(String tenantId, String sessionId, String action, String details) {
        if (tenantId == null) {
            log.debug("Skipping audit log — no tenantId in thread-local (stub mode)");
            return;
        }
        try {
            String payload = """
                {"action":"%s","session_id":"%s","tenant_id":"%s","details":"%s"}
                """.formatted(action, sessionId, tenantId, details).strip();

            String hmac = computeHmac(payload);
            String payloadHash = sha256Hex(payload);

            jdbc.update(
                """
                INSERT INTO audit_log
                    (tenant_id, session_id, event_type, payload_hash, hmac_sig)
                VALUES (?::uuid, ?::uuid, ?, ?, ?)
                """,
                tenantId, sessionId, action.toUpperCase(), payloadHash, hmac);
        } catch (Exception e) {
            // Never let audit log failure surface as a user-facing error
            log.warn("Audit log write failed: tenantId={} sessionId={} error={}",
                tenantId, sessionId, e.getMessage());
        }
    }

    private String computeHmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                AUDIT_KEY_FALLBACK.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmac);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }

    private String sha256Hex(String input) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
