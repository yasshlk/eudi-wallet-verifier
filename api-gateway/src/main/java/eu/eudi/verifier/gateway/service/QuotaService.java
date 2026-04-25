package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Per-tenant monthly quota enforcement.
 *
 * Key pattern: quota:{tenant_id}:{YYYY}:{MM}
 * Atomically incremented via Redis INCR.
 * Synced to Postgres every 5 minutes by a scheduled job.
 */
@Service
public class QuotaService {

    private static final Logger log = LoggerFactory.getLogger(QuotaService.class);
    private static final DateTimeFormatter YEAR_MONTH_FMT = DateTimeFormatter.ofPattern("yyyy:MM");
    private static final Duration WARN_KEY_TTL = Duration.ofDays(35);

    private final StringRedisTemplate redis;
    private final MeterRegistry meterRegistry;
    private final JdbcTemplate jdbc;
    private final BrevoEmailService brevoEmailService;

    public QuotaService(StringRedisTemplate redis, MeterRegistry meterRegistry,
                        JdbcTemplate jdbc, BrevoEmailService brevoEmailService) {
        this.redis = redis;
        this.meterRegistry = meterRegistry;
        this.jdbc = jdbc;
        this.brevoEmailService = brevoEmailService;
    }

    /**
     * Check the tenant hasn't exceeded their monthly quota, then atomically increment.
     * Throws QuotaExceededException if the limit is reached.
     *
     * <p>Sandbox verifications (authenticated with {@code sk_test_*} keys) never
     * consume quota — the method returns immediately without touching Redis.
     */
    public void checkAndIncrement(String tenantId) {
        if (TenantContext.isSandbox()) {
            log.debug("Sandbox mode — quota check skipped for tenant={}", tenantId);
            return;
        }
        String key = quotaKey(tenantId);
        String current = redis.opsForValue().get(key);
        long count = current != null ? Long.parseLong(current) : 0L;

        // TODO: Load per-tenant limit from DB (default 1000 for Starter)
        long limit = 1000L;

        if (count >= limit) {
            meterRegistry.counter("eudi.quota.exceeded", "tenant", tenantId).increment();
            maybeDispatch100Warning(tenantId, count, limit);
            throw new QuotaExceededException("Monthly quota of " + limit + " verifications exceeded");
        }

        Long newCount = redis.opsForValue().increment(key);
        log.debug("Quota incremented: tenant={} count={}/{}", tenantId, newCount, limit);

        if (newCount == null) return;

        // Warn at 80%
        if (newCount >= (long) (limit * 0.8) && newCount < limit) {
            log.warn("Quota warning: tenant={} at {}% of limit", tenantId,
                (int) ((double) newCount / limit * 100));
            meterRegistry.counter("eudi.quota.warning", "tenant", tenantId).increment();
            maybeDispatch80Warning(tenantId, newCount, limit);
        }

        // Warn at 100% (first request that hits the cap after increment reaches limit)
        if (newCount >= limit) {
            maybeDispatch100Warning(tenantId, newCount, limit);
        }
    }

    public long getCurrentCount(String tenantId) {
        String value = redis.opsForValue().get(quotaKey(tenantId));
        return value != null ? Long.parseLong(value) : 0L;
    }

    // ── Warning dispatch helpers ──────────────────────────────────────────────

    private void maybeDispatch80Warning(String tenantId, long used, long limit) {
        String warnKey = warnKey("80", tenantId);
        Boolean absent = redis.opsForValue().setIfAbsent(warnKey, "1", WARN_KEY_TTL);
        if (Boolean.TRUE.equals(absent)) {
            lookupTenantEmailAndPlan(tenantId, (email, planName) ->
                brevoEmailService.sendQuotaWarning80Email(email, planName, used, limit));
        }
    }

    private void maybeDispatch100Warning(String tenantId, long used, long limit) {
        String warnKey = warnKey("100", tenantId);
        Boolean absent = redis.opsForValue().setIfAbsent(warnKey, "1", WARN_KEY_TTL);
        if (Boolean.TRUE.equals(absent)) {
            lookupTenantEmailAndPlan(tenantId, (email, planName) ->
                brevoEmailService.sendQuotaWarning100Email(email, planName, used, limit));
        }
    }

    /**
     * Looks up (email, plan_name) for a tenant and, if both are present, invokes the callback.
     * Never propagates exceptions — email dispatch must not affect caller.
     */
    private void lookupTenantEmailAndPlan(String tenantId, java.util.function.BiConsumer<String, String> callback) {
        try {
            var rows = jdbc.queryForList(
                "SELECT email, plan_name FROM tenants WHERE id = ?", tenantId);
            if (!rows.isEmpty()) {
                var row = rows.get(0);
                String email    = row.get("email") != null ? row.get("email").toString() : null;
                String planName = row.get("plan_name") != null ? row.get("plan_name").toString() : "starter";
                if (email != null && !email.isBlank()) {
                    callback.accept(email, planName);
                }
            }
        } catch (Exception ex) {
            log.warn("Could not look up tenant email for quota warning: tenantId={}: {}",
                tenantId, ex.getMessage());
        }
    }

    private String quotaKey(String tenantId) {
        return "quota:" + tenantId + ":" + YearMonth.now().format(YEAR_MONTH_FMT);
    }

    private String warnKey(String threshold, String tenantId) {
        String yearMonth = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        return "quota:warn:" + threshold + ":" + tenantId + ":" + yearMonth;
    }
}
