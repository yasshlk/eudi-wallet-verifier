/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Listens for {@link TrustAnchorRevokedEvent} and dispatches email alerts to
 * active Growth and Scale tenants.
 *
 * <p>Starter tenants are excluded — trust anchor revocation alerts are a Growth/Scale feature.
 *
 * <p>Redis deduplication prevents the same alert being sent more than once per 24 hours
 * for a given tenant + revoked-service-set combination.
 *
 * <p>Dedup key pattern: {@code trust:alert:{tenantId}:{sha256-of-sorted-ids}}
 */
@Service
public class TrustAlertNotificationService {

    private static final Logger log = LoggerFactory.getLogger(TrustAlertNotificationService.class);

    private static final Duration DEDUP_TTL = Duration.ofHours(24);

    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final BrevoEmailService brevoEmailService;

    public TrustAlertNotificationService(JdbcTemplate jdbc,
                                          StringRedisTemplate redis,
                                          BrevoEmailService brevoEmailService) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.brevoEmailService = brevoEmailService;
    }

    /**
     * Handles {@link TrustAnchorRevokedEvent}: queries active Growth/Scale tenants and
     * sends a revocation alert email, with Redis deduplication per tenant per alert set.
     */
    @EventListener
    public void onTrustAnchorRevoked(TrustAnchorRevokedEvent event) {
        List<String> revokedIds = event.getRevokedServiceIds();
        if (revokedIds.isEmpty()) {
            return;
        }

        String idsHash = sha256OfSortedIds(revokedIds);
        log.info("TrustAlert: processing revocation event for {} service(s), hash={}",
            revokedIds.size(), idsHash);

        // Query active Growth / Scale / Enterprise tenants only (no Starter)
        List<TenantAlertTarget> targets = queryAlertTargets();

        for (TenantAlertTarget target : targets) {
            String dedupKey = "trust:alert:" + target.tenantId() + ":" + idsHash;
            Boolean absent = redis.opsForValue().setIfAbsent(dedupKey, "1", DEDUP_TTL);
            if (!Boolean.TRUE.equals(absent)) {
                log.debug("TrustAlert: dedup hit for tenant={} — skipping", target.tenantId());
                continue;
            }
            try {
                brevoEmailService.sendTrustAnchorRevokedEmail(target.email(), revokedIds);
                log.info("TrustAlert: alert sent to tenant={}", target.tenantId());
            } catch (Exception ex) {
                log.warn("TrustAlert: failed to dispatch alert for tenant={}: {}",
                    target.tenantId(), ex.getMessage());
            }
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Returns active tenants on Growth, Scale, or Enterprise plans.
     * Excludes suspended and soft-deleted rows.
     */
    private List<TenantAlertTarget> queryAlertTargets() {
        List<TenantAlertTarget> targets = new ArrayList<>();
        try {
            var rows = jdbc.queryForList("""
                SELECT id, email, plan_name
                FROM tenants
                WHERE deleted_at IS NULL
                  AND suspended_at IS NULL
                  AND LOWER(plan_name) IN ('growth', 'scale', 'enterprise')
                """);

            for (var row : rows) {
                String tenantId = row.get("id") != null ? row.get("id").toString() : null;
                String email    = row.get("email") != null ? row.get("email").toString() : null;
                if (tenantId != null && email != null && !email.isBlank()) {
                    targets.add(new TenantAlertTarget(tenantId, email));
                }
            }
        } catch (Exception ex) {
            log.warn("TrustAlert: could not query alert targets: {}", ex.getMessage());
        }
        return targets;
    }

    /**
     * Produces a stable SHA-256 hex of the sorted, joined service IDs.
     * Used as the dedup key suffix so identical revocation sets map to the same key.
     */
    static String sha256OfSortedIds(List<String> ids) {
        List<String> sorted = new ArrayList<>(ids);
        java.util.Collections.sort(sorted);
        String joined = String.join("|", sorted);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(joined.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            // SHA-256 is guaranteed by the JVM spec — unreachable
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    /** Minimal value type for tenant alert targets. */
    private record TenantAlertTarget(String tenantId, String email) {}
}
