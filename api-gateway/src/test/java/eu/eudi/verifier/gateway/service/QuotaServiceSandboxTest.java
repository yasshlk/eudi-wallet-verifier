/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Verifies sandbox short-circuit behaviour in {@link QuotaService}.
 *
 * <p>When {@link TenantContext#isSandbox()} is {@code true}, quota checks must
 * be no-ops — Redis must never be queried or incremented.
 */
@DisplayName("QuotaService — sandbox mode")
class QuotaServiceSandboxTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private QuotaService quotaService;

    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        quotaService = new QuotaService(redis, new SimpleMeterRegistry(), null, null);
    }

    @AfterEach
    void tearDown() {
        // Always clear thread-local state between tests
        TenantContext.clear();
    }

    // ── Sandbox mode ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("isSandbox=true → checkAndIncrement is a no-op; Redis never called")
    void sandbox_checkAndIncrement_noOp() {
        TenantContext.setEnvironment("SANDBOX");

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("sandbox-tenant"),
            "Sandbox quota check must never throw");

        verifyNoInteractions(redis);
        verifyNoInteractions(valueOps);
    }

    @Test
    @DisplayName("isSandbox=true → Redis opsForValue never invoked")
    void sandbox_redisOpsForValue_neverInvoked() {
        TenantContext.setEnvironment("SANDBOX");

        quotaService.checkAndIncrement("sandbox-tenant");

        verify(redis, never()).opsForValue();
    }

    // ── Production mode (control group) ────────────────────────────────────────

    @Test
    @DisplayName("isSandbox=false → normal quota check proceeds; Redis is queried")
    void production_checkAndIncrement_proceedsNormally() {
        TenantContext.setEnvironment("PRODUCTION");
        when(valueOps.get(anyString())).thenReturn("0");
        when(valueOps.increment(anyString())).thenReturn(1L);

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("prod-tenant"),
            "Under-quota PRODUCTION check must not throw");

        verify(valueOps, atLeastOnce()).get(anyString());
        verify(valueOps, times(1)).increment(anyString());
    }

    @Test
    @DisplayName("no environment set (null) → treated as PRODUCTION; Redis is queried")
    void noEnvironment_treatedAsProduction() {
        // TenantContext.clear() was called in setUp — environment is null
        when(valueOps.get(anyString())).thenReturn("0");
        when(valueOps.increment(anyString())).thenReturn(1L);

        assertDoesNotThrow(() -> quotaService.checkAndIncrement("tenant-no-env"));

        verify(valueOps, atLeastOnce()).get(anyString());
    }
}
