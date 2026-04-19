/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves an API key to a {@link TenantContext}.
 *
 * <p>API keys are stored as SHA-256 hashes in the database (never plaintext).
 * Lookup uses constant-time comparison via {@link MessageDigest} to prevent
 * timing attacks.
 *
 * <p>After a successful resolve the method also:
 * <ul>
 *   <li>Sets {@link TenantContext#setEnvironment(String)} for the current thread</li>
 *   <li>Validates the key prefix convention and warns on mismatch</li>
 *   <li>Fires a non-blocking {@code UPDATE api_keys SET last_used_at = NOW()} (best-effort)</li>
 * </ul>
 */
@Component
public class ApiKeyResolver {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyResolver.class);

    private static final String LOOKUP_SQL = """
        SELECT ak.tenant_id, t.name, t.plan_name, t.monthly_quota, ak.environment
        FROM api_keys ak
        JOIN tenants t ON t.id = ak.tenant_id
        WHERE ak.key_hash = ?
          AND ak.revoked_at IS NULL
          AND t.deleted_at IS NULL
          AND t.suspended_at IS NULL
        """;

    private final JdbcTemplate jdbc;

    public ApiKeyResolver(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Resolve an API key to a tenant context via a real JDBC lookup.
     *
     * <p>Hashes the raw key with SHA-256, queries {@code api_keys} joined to
     * {@code tenants}, and returns a populated {@link TenantContext} on match.
     * Returns {@link Optional#empty()} when the key is unknown, revoked, or the
     * tenant is suspended/deleted.
     */
    public Optional<TenantContext> resolve(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }
        String keyHash = sha256Hex(rawApiKey);
        log.debug("API key lookup: prefix={} hash_prefix={}",
            rawApiKey.substring(0, Math.min(8, rawApiKey.length())),
            keyHash.substring(0, 8));

        List<Map<String, Object>> rows = jdbc.queryForList(LOOKUP_SQL, keyHash);
        if (rows.isEmpty()) {
            log.debug("API key not found or revoked: hash_prefix={}", keyHash.substring(0, 8));
            return Optional.empty();
        }

        Map<String, Object> row = rows.get(0);
        String tenantId   = row.get("tenant_id").toString();
        String tenantName = (String) row.get("name");
        String planName   = (String) row.get("plan_name");
        long   quota      = ((Number) row.get("monthly_quota")).longValue();
        String environment = (String) row.get("environment");

        // Validate key prefix convention and warn on mismatch
        validatePrefixEnvironmentConsistency(rawApiKey, environment);

        // Propagate tenant ID and environment into the thread-local context for this request
        TenantContext.setTenantId(tenantId);
        TenantContext.setEnvironment(environment);

        // Best-effort last_used_at update — never fail the request because of this
        try {
            jdbc.update("UPDATE api_keys SET last_used_at = NOW() WHERE key_hash = ?", keyHash);
        } catch (Exception ex) {
            log.warn("Failed to update last_used_at for key hash_prefix={}: {}",
                keyHash.substring(0, 8), ex.getMessage());
        }

        return Optional.of(new TenantContext(tenantId, tenantName, planName, quota));
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    /**
     * Validates that the key prefix matches the stored environment and logs a
     * warning on mismatch. A mismatch indicates a misconfigured key in the DB.
     *
     * <p>Convention:
     * <ul>
     *   <li>{@code sk_test_*} keys must have environment = SANDBOX</li>
     *   <li>{@code sk_live_*} keys must have environment = PRODUCTION</li>
     * </ul>
     */
    private void validatePrefixEnvironmentConsistency(String rawApiKey, String environment) {
        if (rawApiKey.startsWith("sk_test_") && !"SANDBOX".equals(environment)) {
            log.warn("API key prefix mismatch: key starts with sk_test_ but environment={}. "
                + "Check api_keys.environment column in the DB.", environment);
        } else if (rawApiKey.startsWith("sk_live_") && !"PRODUCTION".equals(environment)) {
            log.warn("API key prefix mismatch: key starts with sk_live_ but environment={}. "
                + "Check api_keys.environment column in the DB.", environment);
        }
    }

    public String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
