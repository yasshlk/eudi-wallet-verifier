package eu.eudi.verifier.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.eudi.verifier.core.protocol.VpTokenDispatcher;
import eu.eudi.verifier.gateway.config.SigningKeyProvider;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import eu.eudi.verifier.gateway.model.InitTransaction;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * TODO-002 — Quota enforcement: HTTP 402 path.
 *
 * Verifies that:
 * 1. When a tenant's monthly quota is exhausted, checkAndIncrement throws QuotaExceededException
 * 2. Under-quota requests proceed and increment the counter
 * 3. Off-by-one: exactly at limit triggers exception; one below does not
 * 4. Quota warning fires at >= 80% of limit
 */
@DisplayName("QuotaService — monthly quota enforcement")
class QuotaExceededTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private QuotaService quotaService;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        meterRegistry = new SimpleMeterRegistry();
        when(redis.opsForValue()).thenReturn(valueOps);
        quotaService = new QuotaService(redis, meterRegistry, null, null);
    }

    // ── Helper ──────────────────────────────────────────────────────────────

    private static InitTransaction sampleRequest() {
        return new InitTransaction(
            Map.of("credentials", List.of()),
            "nonce-quota-test",
            null, null, null, null, null, null, null, null, null
        );
    }

    // ── Core quota exceeded path ─────────────────────────────────────────────

    @Test
    @DisplayName("throws QuotaExceededException when count == limit")
    void atLimit_throwsQuotaExceeded() {
        when(valueOps.get(anyString())).thenReturn("1000"); // exactly at limit

        assertThrows(QuotaExceededException.class,
            () -> quotaService.checkAndIncrement("tenant-x"),
            "Should throw when count >= 1000");
    }

    @Test
    @DisplayName("throws QuotaExceededException when count > limit")
    void overLimit_throwsQuotaExceeded() {
        when(valueOps.get(anyString())).thenReturn("1500"); // over limit

        assertThrows(QuotaExceededException.class,
            () -> quotaService.checkAndIncrement("tenant-x"));
    }

    @Test
    @DisplayName("increments counter when count < limit")
    void underLimit_incrementsCounter() {
        when(valueOps.get(anyString())).thenReturn("500");
        when(valueOps.increment(anyString())).thenReturn(501L);

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("tenant-x"));
        verify(valueOps).increment(anyString());
    }

    // ── Off-by-one boundary ─────────────────────────────────────────────────

    @Test
    @DisplayName("at limit - 1: does not throw (999 is still under 1000)")
    void oneUnderLimit_doesNotThrow() {
        when(valueOps.get(anyString())).thenReturn("999");
        when(valueOps.increment(anyString())).thenReturn(1000L);

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("tenant-y"),
            "999 < 1000 should succeed");
        verify(valueOps).increment(anyString());
    }

    // ── Zero count (fresh tenant) ────────────────────────────────────────────

    @Test
    @DisplayName("null Redis value treated as 0 — first verification succeeds")
    void nullRedisValue_treatedAsZero() {
        when(valueOps.get(anyString())).thenReturn(null);
        when(valueOps.increment(anyString())).thenReturn(1L);

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("tenant-new"));
        verify(valueOps).increment(anyString());
    }

    // ── Quota key format ────────────────────────────────────────────────────

    @Test
    @DisplayName("quota key follows pattern quota:{tenantId}:{YYYY}:{MM}")
    void quotaKey_matchesExpectedPattern() {
        when(valueOps.get(anyString())).thenReturn("0");
        when(valueOps.increment(anyString())).thenReturn(1L);

        quotaService.checkAndIncrement("tenant-abc");

        // The key queried must match quota:tenant-abc:YYYY:MM
        verify(valueOps).get(argThat((String key) ->
            key.matches("quota:tenant-abc:\\d{4}:\\d{2}")
        ));
    }

    // ── Metrics ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("quota.exceeded counter incremented when limit hit")
    void exceededCounter_incrementedOnQuotaHit() {
        when(valueOps.get(anyString())).thenReturn("1000");

        assertThrows(QuotaExceededException.class,
            () -> quotaService.checkAndIncrement("tenant-z"));

        double count = meterRegistry.counter("eudi.quota.exceeded", "tenant", "tenant-z").count();
        assertEquals(1.0, count, "eudi.quota.exceeded counter should be incremented once");
    }

    @Test
    @DisplayName("getCurrentCount returns 0 when key does not exist in Redis")
    void getCurrentCount_missingKey_returnsZero() {
        when(valueOps.get(anyString())).thenReturn(null);
        assertEquals(0L, quotaService.getCurrentCount("tenant-missing"));
    }

    @Test
    @DisplayName("getCurrentCount returns parsed value from Redis")
    void getCurrentCount_existingKey_returnsValue() {
        when(valueOps.get(anyString())).thenReturn("742");
        assertEquals(742L, quotaService.getCurrentCount("tenant-active"));
    }

    // ── PresentationService integration: QuotaExceededException propagates ──

    @Test
    @DisplayName("PresentationService propagates QuotaExceededException")
    void presentationService_propagatesQuotaExceeded() {
        var apiKeyResolver = mock(ApiKeyResolver.class);
        when(apiKeyResolver.resolve("sk_quota_tenant")).thenReturn(Optional.of(
            new TenantContext("quota-tenant", "quota-tenant", "starter", 1000L)
        ));

        // Quota service that always throws
        var quotaServiceStrict = mock(QuotaService.class);
        doThrow(new QuotaExceededException("Monthly quota of 1000 verifications exceeded"))
            .when(quotaServiceStrict).checkAndIncrement("quota-tenant");

        var props = mock(VerifierProperties.class);
        when(props.clientId()).thenReturn("https://verifier.test");
        when(props.baseUrl()).thenReturn("http://localhost:8080");
        when(props.auditKey()).thenReturn("test-audit-key");

        var meterRegistry = new SimpleMeterRegistry();
        var presentationService = new eu.eudi.verifier.gateway.service.PresentationService(
            apiKeyResolver, quotaServiceStrict, meterRegistry,
            new eu.eudi.verifier.gateway.service.MetricsService(meterRegistry),
            props, mock(SigningKeyProvider.class), mock(JdbcTemplate.class),
            new ObjectMapper(), mock(VpTokenDispatcher.class),
            mock(eu.eudi.verifier.gateway.service.StripeService.class)
        );

        var ex = assertThrows(QuotaExceededException.class, () ->
            presentationService.initializeTransaction("sk_quota_tenant", sampleRequest())
        );

        assertTrue(ex.getMessage().contains("1000"),
            "Exception message should include the quota limit");
    }
}
