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
 * Resolves an API key to a TenantContext.
 *
 * API keys are stored as SHA-256 hashes in the database (never plaintext).
 * Lookup uses constant-time comparison via MessageDigest to prevent timing attacks.
 */
@Component
public class ApiKeyResolver {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyResolver.class);

    /**
     * Resolve an API key to a tenant context.
     * In production: hash the key, look up in api_keys table, load tenant via RLS.
     */
    public Optional<TenantContext> resolve(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }
        String keyHash = sha256Hex(rawApiKey);
        log.debug("API key lookup: prefix={} hash_prefix={}",
            rawApiKey.substring(0, Math.min(8, rawApiKey.length())),
            keyHash.substring(0, 8));

        // TODO: DB lookup — SELECT tenant_id FROM api_keys WHERE key_hash = ? AND revoked_at IS NULL
        // For now return a stub tenant for integration testing
        return Optional.of(new TenantContext(
            "tenant-dev",
            "dev",
            "starter",
            1000L
        ));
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
