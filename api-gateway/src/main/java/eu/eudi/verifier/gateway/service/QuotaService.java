package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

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

    private final StringRedisTemplate redis;
    private final MeterRegistry meterRegistry;

    public QuotaService(StringRedisTemplate redis, MeterRegistry meterRegistry) {
        this.redis = redis;
        this.meterRegistry = meterRegistry;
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
            throw new QuotaExceededException("Monthly quota of " + limit + " verifications exceeded");
        }

        Long newCount = redis.opsForValue().increment(key);
        log.debug("Quota incremented: tenant={} count={}/{}", tenantId, newCount, limit);

        // Warn at 80%
        if (newCount != null && newCount >= limit * 0.8) {
            log.warn("Quota warning: tenant={} at {}% of limit", tenantId,
                (int) ((double) newCount / limit * 100));
            meterRegistry.counter("eudi.quota.warning", "tenant", tenantId).increment();
        }
    }

    public long getCurrentCount(String tenantId) {
        String value = redis.opsForValue().get(quotaKey(tenantId));
        return value != null ? Long.parseLong(value) : 0L;
    }

    private String quotaKey(String tenantId) {
        return "quota:" + tenantId + ":" + YearMonth.now().format(YEAR_MONTH_FMT);
    }
}
