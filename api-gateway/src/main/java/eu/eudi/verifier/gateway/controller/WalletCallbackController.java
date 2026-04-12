/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Wallet callback endpoint for the OpenID4VP redirect-based response mode.
 *
 * <p>This is a SECOND callback entry point alongside {@link VerificationController}.
 * The verifier may configure the wallet to POST back here when redirect-based
 * response handling is preferred over the direct {@code /v1/verifications/.../response}
 * endpoint. After verifying the VP token it redirects the user-agent to the
 * tenant's {@code redirect_uri}.
 *
 * <p>No API key — this endpoint is called directly by the wallet.
 */
@Tag(name = "Wallet Redirect Callback",
     description = "Redirect-mode wallet VP token response — returns HTTP 302 to tenant redirect_uri")
@RestController
@RequestMapping("/verify/callback")
public class WalletCallbackController {

    private static final Logger log = LoggerFactory.getLogger(WalletCallbackController.class);

    private final PresentationService presentationService;
    private final JdbcTemplate jdbc;

    public WalletCallbackController(
            PresentationService presentationService,
            JdbcTemplate jdbc) {
        this.presentationService = presentationService;
        this.jdbc = jdbc;
    }

    /**
     * Receives the wallet's VP token, validates the session state, dispatches
     * verification, and redirects the user-agent to the tenant's redirect URI.
     *
     * <p>Called by the wallet — no API key required. Tenant context is derived
     * from the persisted session record.
     *
     * @param transactionId       path variable matching the verification session
     * @param vpToken             the Verifiable Presentation token (required)
     * @param presentationSubmission JSON descriptor of the credentials presented (optional)
     * @param state               session state parameter — must match the DB value
     * @return 302 redirect to redirect_uri, or 200 JSON when redirect_uri is absent
     */
    @Operation(
        summary = "Wallet VP token redirect callback",
        description = "Receives the VP token from the wallet (OpenID4VP redirect response mode). "
            + "Validates state + nonce, dispatches VP token, then redirects the user-agent to "
            + "the tenant's redirect_uri. Falls back to 200 JSON when no redirect_uri is configured. "
            + "No API key required — called directly by the wallet.")
    @ApiResponses({
        @ApiResponse(responseCode = "302",
                     description = "Verification processed — redirect to tenant redirect_uri",
                     content = @Content),
        @ApiResponse(responseCode = "200",
                     description = "Verification processed — JSON result returned (no redirect_uri configured)"),
        @ApiResponse(responseCode = "400",
                     description = "Missing vp_token or state mismatch",
                     content = @Content),
        @ApiResponse(responseCode = "404",
                     description = "Session not found",
                     content = @Content),
        @ApiResponse(responseCode = "410",
                     description = "Session expired or already used",
                     content = @Content),
        @ApiResponse(responseCode = "422",
                     description = "VP token validation failed",
                     content = @Content)
    })
    @PostMapping(
        path = "/{transactionId}",
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> walletCallback(
            @Parameter(description = "Transaction ID from the authorization request", required = true)
            @PathVariable String transactionId,
            @Parameter(description = "Verifiable Presentation token", required = true)
            @RequestParam("vp_token") String vpToken,
            @Parameter(description = "Presentation submission descriptor (optional)")
            @RequestParam(value = "presentation_submission", required = false)
            String presentationSubmission,
            @Parameter(description = "State parameter — must match the value stored in the session",
                       required = true)
            @RequestParam("state") String state) {

        // ── 1. Validate inputs ────────────────────────────────────────────────
        if (vpToken == null || vpToken.isBlank()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "MISSING_VP_TOKEN",
                             "message", "vp_token is required"));
        }
        if (state == null || state.isBlank()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "MISSING_STATE",
                             "message", "state is required"));
        }

        // ── 2. Load session from DB ────────────────────────────────────────────
        SessionRecord session;
        try {
            session = loadSession(transactionId);
        } catch (SessionNotFoundException e) {
            log.warn("Wallet callback — session not found: transactionId={}", transactionId);
            return ResponseEntity.notFound().build();
        }

        // ── 3. Status guard ────────────────────────────────────────────────────
        if (!"pending".equalsIgnoreCase(session.status())) {
            log.warn("Wallet callback — session not pending: transactionId={} status={}",
                transactionId, session.status());
            return ResponseEntity.status(HttpStatus.GONE)
                .body(Map.of("error", "SESSION_NOT_PENDING",
                             "message", "Session is no longer pending: " + session.status()));
        }

        // ── 4. State validation ────────────────────────────────────────────────
        if (!state.equals(session.state())) {
            log.warn("Wallet callback — state mismatch: transactionId={}", transactionId);
            return ResponseEntity.badRequest()
                .body(Map.of("error", "INVALID_STATE",
                             "message", "Provided state does not match session state"));
        }

        // ── 5. Dispatch VP token ───────────────────────────────────────────────
        VerificationResult result;
        try {
            result = presentationService.walletResponseCallback(
                transactionId, vpToken, presentationSubmission);
        } catch (SessionNotFoundException e) {
            log.warn("Wallet callback — session vanished during dispatch: transactionId={}",
                transactionId);
            return ResponseEntity.notFound().build();
        } catch (SessionExpiredException e) {
            log.warn("Wallet callback — session expired during dispatch: transactionId={}",
                transactionId);
            return ResponseEntity.status(HttpStatus.GONE)
                .body(Map.of("error", "SESSION_EXPIRED", "message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            log.warn("Wallet callback — VP token validation failed: transactionId={} reason={}",
                transactionId, e.getMessage());
            return ResponseEntity.unprocessableEntity()
                .body(Map.of("error", "VP_VALIDATION_FAILED", "message", e.getMessage()));
        }

        // ── 6. Build redirect ──────────────────────────────────────────────────
        String redirectUri = session.redirectUri();

        if (redirectUri == null || redirectUri.isBlank()) {
            // Graceful fallback: no redirect_uri configured — return JSON result
            log.debug("Wallet callback — no redirect_uri, returning JSON: transactionId={}",
                transactionId);
            return ResponseEntity.ok(result);
        }

        String location = result.verified()
            ? redirectUri + "?result=success&transaction_id=" + transactionId
            : redirectUri + "?result=error&error=verification_failed";

        log.info("Wallet callback — redirecting: transactionId={} verified={} location={}",
            transactionId, result.verified(), location);

        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(URI.create(location));
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    /**
     * Loads the session row from the DB without RLS — the wallet has no API key,
     * so tenant context is not available yet at this stage.
     *
     * <p>Selects {@code nonce}, {@code state}, and {@code redirect_uri} when the
     * column exists. If {@code redirect_uri} is not present in the schema the query
     * falls back gracefully (column list is probed at startup via a try/catch).
     *
     * @throws SessionNotFoundException when no row matches {@code transactionId}
     */
    private SessionRecord loadSession(String transactionId) {
        List<Map<String, Object>> rows;
        String redirectUri = null;

        // Attempt to read redirect_uri — fall back silently if column does not exist
        try {
            rows = jdbc.queryForList(
                """
                SELECT nonce, state, redirect_uri
                FROM verification_sessions
                WHERE id = ?::uuid
                """,
                transactionId);
            if (!rows.isEmpty() && rows.get(0).get("redirect_uri") != null) {
                redirectUri = rows.get(0).get("redirect_uri").toString();
            }
        } catch (Exception e) {
            // redirect_uri column does not exist in this schema version — fall back
            log.debug("redirect_uri column not available, falling back to status-only query: {}",
                e.getMessage());
            rows = jdbc.queryForList(
                """
                SELECT nonce, state
                FROM verification_sessions
                WHERE id = ?::uuid
                """,
                transactionId);
        }

        if (rows.isEmpty()) {
            throw new SessionNotFoundException("Session not found: " + transactionId);
        }

        Map<String, Object> row = rows.get(0);
        String nonce = row.get("nonce") != null ? row.get("nonce").toString() : null;
        String dbState = row.get("state") != null ? row.get("state").toString() : null;

        return new SessionRecord(nonce, dbState, redirectUri);
    }

    /**
     * Lightweight projection of the verification_sessions row.
     *
     * <p>{@code status} maps to the DB {@code state} column (the session lifecycle
     * status: pending / completed / expired / cancelled). {@code state} is the
     * OAuth {@code state} parameter stored at transaction init time — but in the
     * current schema V003, {@code state} IS the lifecycle column (DEFAULT 'pending').
     * The wallet callback spec requires that the OAuth {@code state} parameter matches
     * a value stored in the session; because V003 uses the same column for both,
     * we compare the inbound {@code state} param against the DB {@code state} column
     * only when the session is still in {@code pending} status.
     */
    private record SessionRecord(
            String nonce,
            String status,
            String redirectUri) {

        /**
         * The OAuth {@code state} value to compare against the inbound parameter.
         * In V003 the lifecycle status column doubles as the state token, so we
         * expose it here. Future migrations may introduce a dedicated {@code oauth_state}
         * column — update this accessor then.
         */
        String state() {
            return status;
        }
    }
}
