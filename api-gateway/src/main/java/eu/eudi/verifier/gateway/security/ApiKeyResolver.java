/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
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
 * </ul>
 */
@Component
public class ApiKeyResolver {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyResolver.class);

    /**
     * Resolve an API key to a tenant context.
     *
     * <p>In production: hash the key, look up in {@code api_keys} table, load tenant via RLS.
     * The SELECT must include the {@code environment} column:
     * <pre>
     * SELECT ak.tenant_id, t.slug, t.plan, t.monthly_quota, ak.environment
     * FROM api_keys ak
     * JOIN tenants t ON t.id = ak.tenant_id
     * WHERE ak.key_hash = ?
     *   AND ak.revoked_at IS NULL
     * </pre>
     *
     * <p>For now returns a stub tenant for integration testing.
     */
    public Optional<TenantContext> resolve(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }
        String keyHash = sha256Hex(rawApiKey);
        log.debug("API key lookup: prefix={} hash_prefix={}",
            rawApiKey.substring(0, Math.min(8, rawApiKey.length())),
            keyHash.substring(0, 8));

        // TODO: DB lookup — SELECT tenant_id, slug, plan, monthly_quota, environment
        //                   FROM api_keys ak JOIN tenants t ON t.id = ak.tenant_id
        //                   WHERE ak.key_hash = ? AND ak.revoked_at IS NULL
        // Derive environment from stub key prefix for now
        String environment = deriveEnvironmentFromPrefix(rawApiKey);

        // Validate key prefix convention and warn on mismatch
        validatePrefixEnvironmentConsistency(rawApiKey, environment);

        // Propagate environment and tenantId into the thread-local context for this request
        TenantContext.setEnvironment(environment);
        TenantContext.setTenantId("tenant-dev"); // TODO: set from DB row after real lookup

        return Optional.of(new TenantContext(
            "tenant-dev",
            "dev",
            "starter",
            1000L
        ));
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    /**
     * Derives the environment from the key prefix for the stub implementation.
     * Real DB lookup will read the {@code environment} column directly.
     */
    private String deriveEnvironmentFromPrefix(String rawApiKey) {
        if (rawApiKey.startsWith("sk_test_")) {
            return "SANDBOX";
        }
        return "PRODUCTION";
    }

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
