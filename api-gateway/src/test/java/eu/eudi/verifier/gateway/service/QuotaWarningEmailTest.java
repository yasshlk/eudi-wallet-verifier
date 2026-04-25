package eu.eudi.verifier.gateway.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for quota warning email dispatch in {@link QuotaService}.
 *
 * <p>Verifies that 80% and 100% warning emails are fired exactly once per month
 * via Redis dedup ({@code setIfAbsent}), and that re-entering the threshold does
 * not send a duplicate email.
 */
@DisplayName("QuotaService — quota warning email deduplication")
class QuotaWarningEmailTest {

    private static final String TENANT_ID = "tenant-warn-test";
    private static final String TENANT_EMAIL = "ops@example.com";
    private static final String PLAN_NAME = "starter";

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private JdbcTemplate jdbc;
    private BrevoEmailService brevoEmailService;
    private QuotaService quotaService;

    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        jdbc = mock(JdbcTemplate.class);
        brevoEmailService = mock(BrevoEmailService.class);

        when(redis.opsForValue()).thenReturn(valueOps);

        // Default: INCR returns the incremented value
        when(valueOps.increment(anyString())).thenReturn(0L);

        // Stub tenant lookup: return one row with email + plan_name
        when(jdbc.queryForList(anyString(), eq(TENANT_ID)))
            .thenReturn(List.of(Map.of("email", TENANT_EMAIL, "plan_name", PLAN_NAME)));

        quotaService = new QuotaService(redis, new SimpleMeterRegistry(), jdbc, brevoEmailService);
    }

    // ── 80% warning ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("80% warning email sent when usage first crosses 80% threshold")
    void warning80_sentOnFirstCrossing() {
        // Pre-check: 799 (under 80%), INCR returns 800 (exactly 80%)
        when(valueOps.get(anyString())).thenReturn("799");
        when(valueOps.increment(anyString())).thenReturn(800L);
        // Redis key absent → allow dispatch
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:80")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.TRUE);
        // 100% warn key already set (so it doesn't fire)
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:100")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.FALSE);

        quotaService.checkAndIncrement(TENANT_ID);

        verify(brevoEmailService).sendQuotaWarning80Email(TENANT_EMAIL, PLAN_NAME, 800L, 1000L);
        verify(brevoEmailService, never()).sendQuotaWarning100Email(anyString(), anyString(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("80% warning email NOT sent a second time when Redis key already exists")
    void warning80_notSentAgainWhenRedisKeyPresent() {
        when(valueOps.get(anyString())).thenReturn("850");
        when(valueOps.increment(anyString())).thenReturn(851L);
        // Redis key already set → dedup prevents dispatch
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:80")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.FALSE);

        quotaService.checkAndIncrement(TENANT_ID);

        verify(brevoEmailService, never()).sendQuotaWarning80Email(anyString(), anyString(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("80% warning not sent when usage is below 80% threshold")
    void warning80_notSentBelowThreshold() {
        when(valueOps.get(anyString())).thenReturn("500");
        when(valueOps.increment(anyString())).thenReturn(501L);

        quotaService.checkAndIncrement(TENANT_ID);

        verify(brevoEmailService, never()).sendQuotaWarning80Email(anyString(), anyString(), anyLong(), anyLong());
    }

    // ── 100% warning ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("100% warning email sent when usage first reaches the limit (pre-check path)")
    void warning100_sentOnFirstHit_preCheckPath() {
        // count already at limit → throws, but 100% warning fires before the throw
        when(valueOps.get(anyString())).thenReturn("1000");
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:100")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.TRUE);

        try {
            quotaService.checkAndIncrement(TENANT_ID);
        } catch (QuotaExceededException ignored) {
            // expected
        }

        verify(brevoEmailService).sendQuotaWarning100Email(TENANT_EMAIL, PLAN_NAME, 1000L, 1000L);
        verify(brevoEmailService, never()).sendQuotaWarning80Email(anyString(), anyString(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("100% warning email NOT sent a second time when Redis key already exists")
    void warning100_notSentAgainWhenRedisKeyPresent() {
        when(valueOps.get(anyString())).thenReturn("1000");
        // Redis key already set → dedup prevents dispatch
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:100")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.FALSE);

        try {
            quotaService.checkAndIncrement(TENANT_ID);
        } catch (QuotaExceededException ignored) {
            // expected
        }

        verify(brevoEmailService, never()).sendQuotaWarning100Email(anyString(), anyString(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("100% warning email sent when INCR pushes count to the limit (post-increment path)")
    void warning100_sentWhenIncrPushesToLimit() {
        // count is 999, INCR returns 1000 — exactly at limit
        when(valueOps.get(anyString())).thenReturn("999");
        when(valueOps.increment(anyString())).thenReturn(1000L);
        // 80% key already fired this month
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:80")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.FALSE);
        // 100% key absent → allow dispatch
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:100")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.TRUE);

        quotaService.checkAndIncrement(TENANT_ID);

        verify(brevoEmailService).sendQuotaWarning100Email(TENANT_EMAIL, PLAN_NAME, 1000L, 1000L);
    }

    // ── No email when tenant lookup fails ────────────────────────────────────

    @Test
    @DisplayName("no warning email when tenant email lookup returns empty result")
    void warning80_noEmailWhenTenantNotFound() {
        when(valueOps.get(anyString())).thenReturn("799");
        when(valueOps.increment(anyString())).thenReturn(800L);
        when(valueOps.setIfAbsent(
            argThat(k -> k != null && k.contains("warn:80")), eq("1"), any(Duration.class)))
            .thenReturn(Boolean.TRUE);

        // Empty result from DB
        when(jdbc.queryForList(anyString(), eq(TENANT_ID))).thenReturn(List.of());

        quotaService.checkAndIncrement(TENANT_ID);

        verify(brevoEmailService, never()).sendQuotaWarning80Email(anyString(), anyString(), anyLong(), anyLong());
    }

    // ── Redis dedup key format ────────────────────────────────────────────────

    @Test
    @DisplayName("80% dedup key matches pattern quota:warn:80:{tenantId}:{yyyy-MM}")
    void warning80_redisKeyMatchesExpectedPattern() {
        when(valueOps.get(anyString())).thenReturn("799");
        when(valueOps.increment(anyString())).thenReturn(800L);
        when(valueOps.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(Boolean.FALSE);

        quotaService.checkAndIncrement(TENANT_ID);

        verify(valueOps).setIfAbsent(
            argThat((String key) -> key.matches("quota:warn:80:" + TENANT_ID + ":\\d{4}-\\d{2}")),
            eq("1"),
            any(Duration.class)
        );
    }

    @Test
    @DisplayName("100% dedup key matches pattern quota:warn:100:{tenantId}:{yyyy-MM}")
    void warning100_redisKeyMatchesExpectedPattern() {
        when(valueOps.get(anyString())).thenReturn("1000");
        when(valueOps.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(Boolean.FALSE);

        try {
            quotaService.checkAndIncrement(TENANT_ID);
        } catch (QuotaExceededException ignored) {}

        verify(valueOps).setIfAbsent(
            argThat((String key) -> key.matches("quota:warn:100:" + TENANT_ID + ":\\d{4}-\\d{2}")),
            eq("1"),
            any(Duration.class)
        );
    }
}
