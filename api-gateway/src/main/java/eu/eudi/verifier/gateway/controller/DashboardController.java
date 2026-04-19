/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.QuotaService;
import eu.eudi.verifier.gateway.webhook.WebhookUrlValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

/**
 * Dashboard REST API — tenant-scoped endpoints consumed by the frontend SPA.
 *
 * <p>Every request must carry an {@code X-API-Key} header that resolves to a
 * live tenant via {@link ApiKeyResolver}. All database queries are automatically
 * scoped to the authenticated tenant ID.
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);

    private final ApiKeyResolver apiKeyResolver;
    private final JdbcTemplate jdbc;
    private final QuotaService quotaService;
    private final WebhookUrlValidator webhookUrlValidator;

    public DashboardController(
            ApiKeyResolver apiKeyResolver,
            JdbcTemplate jdbc,
            QuotaService quotaService,
            WebhookUrlValidator webhookUrlValidator) {
        this.apiKeyResolver = apiKeyResolver;
        this.jdbc = jdbc;
        this.quotaService = quotaService;
        this.webhookUrlValidator = webhookUrlValidator;
    }

    // ── Auth helper ───────────────────────────────────────────────────────────

    /**
     * Resolves the {@code X-API-Key} header to a {@link TenantContext}.
     * Throws 401 if the key is missing, unknown, revoked, or the tenant is inactive.
     */
    private TenantContext authenticate(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(UNAUTHORIZED, "X-API-Key header is required");
        }
        return apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid or revoked API key"));
    }

    // ── GET /overview ─────────────────────────────────────────────────────────

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {

        TenantContext ctx = authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        long quotaUsed = quotaService.getCurrentCount(tenantId);

        Long quotaLimit = jdbc.queryForObject(
            "SELECT monthly_quota FROM tenants WHERE id = ?::uuid", Long.class, tenantId);

        Long totalVerifications = jdbc.queryForObject(
            "SELECT COUNT(*) FROM verification_sessions WHERE tenant_id = ?::uuid",
            Long.class, tenantId);

        Long successCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM verification_sessions WHERE tenant_id = ?::uuid AND state = 'completed'",
            Long.class, tenantId);

        Long activeSessions = jdbc.queryForObject(
            "SELECT COUNT(*) FROM verification_sessions WHERE tenant_id = ?::uuid AND state = 'pending'",
            Long.class, tenantId);

        Long webhooksCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM webhooks WHERE tenant_id = ?::uuid",
            Long.class, tenantId);

        long total = totalVerifications != null ? totalVerifications : 0L;
        long success = successCount != null ? successCount : 0L;
        double successRate = total > 0 ? Math.round((double) success / total * 1000.0) / 10.0 : 0.0;

        var body = new LinkedHashMap<String, Object>();
        body.put("quotaUsed", quotaUsed);
        body.put("quotaLimit", quotaLimit != null ? quotaLimit : ctx.monthlyQuota());
        body.put("totalVerifications", total);
        body.put("successCount", success);
        body.put("successRate", successRate);
        body.put("activeSessions", activeSessions != null ? activeSessions : 0L);
        body.put("webhooksCount", webhooksCount != null ? webhooksCount : 0L);

        return ResponseEntity.ok(body);
    }

    // ── GET /sessions ─────────────────────────────────────────────────────────

    @GetMapping("/sessions")
    public ResponseEntity<Map<String, Object>> listSessions(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        int clampedSize = Math.min(size, 100);
        int offset = page * clampedSize;

        var conditions = new ArrayList<String>();
        var params = new ArrayList<Object>();
        conditions.add("tenant_id = ?::uuid");
        params.add(tenantId);

        if (state != null && !state.isBlank()) {
            conditions.add("state = ?");
            params.add(state);
        }
        if (from != null && !from.isBlank()) {
            conditions.add("created_at >= ?::timestamptz");
            params.add(from);
        }
        if (to != null && !to.isBlank()) {
            conditions.add("created_at <= ?::timestamptz");
            params.add(to);
        }

        String where = String.join(" AND ", conditions);

        String countSql = "SELECT COUNT(*) FROM verification_sessions WHERE " + where;
        Long total = jdbc.queryForObject(countSql, Long.class, params.toArray());

        params.add(clampedSize);
        params.add(offset);
        String dataSql = "SELECT id, state, created_at, expires_at, updated_at " +
            "FROM verification_sessions WHERE " + where +
            " ORDER BY created_at DESC LIMIT ? OFFSET ?";

        List<Map<String, Object>> rows = jdbc.queryForList(dataSql, params.toArray());

        return ResponseEntity.ok(Map.of(
            "content", rows,
            "totalElements", total != null ? total : 0L,
            "page", page,
            "size", clampedSize
        ));
    }

    // ── GET /sessions/{id} ────────────────────────────────────────────────────

    @GetMapping("/sessions/{id}")
    public ResponseEntity<Map<String, Object>> getSession(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @PathVariable String id) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT vs.id, vs.state, vs.created_at, vs.expires_at,
                   vr.credential_type, vr.verified, vr.claims
            FROM verification_sessions vs
            LEFT JOIN verification_results vr ON vr.session_id = vs.id
            WHERE vs.id = ?::uuid AND vs.tenant_id = ?::uuid
            """, id, tenantId);

        if (rows.isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "Session not found: " + id);
        }

        return ResponseEntity.ok(rows.get(0));
    }

    // ── GET /api-keys ─────────────────────────────────────────────────────────

    @GetMapping("/api-keys")
    public ResponseEntity<List<Map<String, Object>>> listApiKeys(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        List<Map<String, Object>> keys = jdbc.queryForList("""
            SELECT id, label, key_prefix, environment, created_at, last_used_at, revoked_at
            FROM api_keys
            WHERE tenant_id = ?::uuid AND revoked_at IS NULL
            ORDER BY created_at DESC
            """, tenantId);

        return ResponseEntity.ok(keys);
    }

    // ── POST /api-keys ────────────────────────────────────────────────────────

    @PostMapping("/api-keys")
    public ResponseEntity<Map<String, Object>> createApiKey(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody CreateApiKeyRequest body) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        String environment = body.environment() != null ? body.environment().toUpperCase() : "SANDBOX";
        String prefix = "PRODUCTION".equals(environment) ? "sk_live_" : "sk_test_";
        String rawKey = prefix + generateRandomSuffix();
        String keyHash = sha256Hex(rawKey);
        String keyPrefix = rawKey.substring(0, Math.min(8, rawKey.length()));
        String keyId = UUID.randomUUID().toString();
        String label = body.label() != null ? body.label() : "API Key";

        jdbc.update("""
            INSERT INTO api_keys (id, tenant_id, key_hash, key_prefix, label, environment)
            VALUES (?::uuid, ?::uuid, ?, ?, ?, ?)
            """, keyId, tenantId, keyHash, keyPrefix, label, environment);

        log.info("Dashboard: api-key created id={} tenant={} env={}", keyId, tenantId, environment);

        var body2 = new LinkedHashMap<String, Object>();
        body2.put("id", keyId);
        body2.put("rawKey", rawKey);
        body2.put("label", label);
        body2.put("environment", environment);
        body2.put("createdAt", java.time.Instant.now().toString());

        return ResponseEntity.status(201).body(body2);
    }

    // ── DELETE /api-keys/{id} ─────────────────────────────────────────────────

    @DeleteMapping("/api-keys/{id}")
    public ResponseEntity<Void> revokeApiKey(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @PathVariable String id) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        int updated = jdbc.update("""
            UPDATE api_keys SET revoked_at = NOW()
            WHERE id = ?::uuid AND tenant_id = ?::uuid AND revoked_at IS NULL
            """, id, tenantId);

        if (updated == 0) {
            throw new ResponseStatusException(NOT_FOUND, "API key not found or already revoked: " + id);
        }
        return ResponseEntity.noContent().build();
    }

    // ── GET /webhooks ─────────────────────────────────────────────────────────

    @GetMapping("/webhooks")
    public ResponseEntity<List<Map<String, Object>>> listWebhooks(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        List<Map<String, Object>> hooks = jdbc.queryForList("""
            SELECT id, url, events, created_at
            FROM webhooks
            WHERE tenant_id = ?::uuid
            ORDER BY created_at DESC
            """, tenantId);

        return ResponseEntity.ok(hooks);
    }

    // ── POST /webhooks ────────────────────────────────────────────────────────

    @PostMapping("/webhooks")
    public ResponseEntity<Map<String, Object>> createWebhook(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody CreateWebhookRequest body) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        // SSRF validation — throws 400 on failure
        try {
            webhookUrlValidator.validate(body.url());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        String webhookId = UUID.randomUUID().toString();
        String secretHash = body.secret() != null && !body.secret().isBlank()
            ? sha256Hex(body.secret())
            : null;

        // events is stored as text[] in Postgres — pass as a SQL array
        String[] eventsArray = body.events() != null
            ? body.events().toArray(new String[0])
            : new String[0];

        jdbc.update("""
            INSERT INTO webhooks (id, tenant_id, url, events, secret_hash)
            VALUES (?::uuid, ?::uuid, ?, ?::text[], ?)
            """,
            webhookId,
            tenantId,
            body.url(),
            jdbc.getDataSource() != null
                ? toPostgresArray(eventsArray)
                : Arrays.toString(eventsArray),
            secretHash);

        log.info("Dashboard: webhook created id={} tenant={} url={}", webhookId, tenantId, body.url());

        var response = new LinkedHashMap<String, Object>();
        response.put("id", webhookId);
        response.put("url", body.url());
        response.put("events", body.events() != null ? body.events() : List.of());
        response.put("createdAt", java.time.Instant.now().toString());

        return ResponseEntity.status(201).body(response);
    }

    // ── DELETE /webhooks/{id} ─────────────────────────────────────────────────

    @DeleteMapping("/webhooks/{id}")
    public ResponseEntity<Void> deleteWebhook(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @PathVariable String id) {

        authenticate(apiKey);
        String tenantId = TenantContext.getCurrentTenantId();

        int deleted = jdbc.update("""
            DELETE FROM webhooks WHERE id = ?::uuid AND tenant_id = ?::uuid
            """, id, tenantId);

        if (deleted == 0) {
            throw new ResponseStatusException(NOT_FOUND, "Webhook not found: " + id);
        }
        return ResponseEntity.noContent().build();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** 32 random URL-safe base64 characters (no padding). */
    private String generateRandomSuffix() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Converts a Java String array to a Postgres literal array string,
     * e.g. {@code {"event.one","event.two"}}.
     */
    private String toPostgresArray(String[] values) {
        if (values == null || values.length == 0) return "{}";
        var sb = new StringBuilder("{");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(values[i].replace("\"", "\\\"")).append('"');
        }
        sb.append('}');
        return sb.toString();
    }

    // ── Request body records ──────────────────────────────────────────────────

    public record CreateApiKeyRequest(String label, String environment) {}

    public record CreateWebhookRequest(String url, List<String> events, String secret) {}
}
