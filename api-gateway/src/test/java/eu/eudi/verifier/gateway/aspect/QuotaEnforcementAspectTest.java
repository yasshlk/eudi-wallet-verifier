package eu.eudi.verifier.gateway.aspect;

import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.QuotaExceededException;
import eu.eudi.verifier.gateway.service.QuotaService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuotaEnforcementAspect — quota and billing event behaviour")
class QuotaEnforcementAspectTest {

    @Mock
    private QuotaService quotaService;

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private ProceedingJoinPoint pjp;

    private QuotaEnforcementAspect aspect;

    private static final String TENANT_ID = "550e8400-e29b-41d4-a716-446655440000";

    @BeforeEach
    void setUp() {
        aspect = new QuotaEnforcementAspect(quotaService, jdbc, new eu.eudi.verifier.gateway.service.MetricsService(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
    }

    @Test
    @DisplayName("QuotaExceededException is propagated when quota is exhausted")
    void quotaExceeded_propagatesException() {
        setupRequest("/verify/initiate", TENANT_ID);
        doThrow(new QuotaExceededException("Monthly quota exceeded"))
            .when(quotaService).checkAndIncrement(TENANT_ID);

        assertThatThrownBy(() -> aspect.enforceQuota(pjp))
            .isInstanceOf(QuotaExceededException.class)
            .hasMessageContaining("Monthly quota exceeded");

        // JdbcTemplate must not be called — no billing event on quota failure
        verifyNoInteractions(jdbc);
    }

    @Test
    @DisplayName("billing_events INSERT is called after successful verification")
    void quotaOk_insertsBillingEvent() throws Throwable {
        setupRequest("/verify/initiate", TENANT_ID);
        when(pjp.proceed()).thenReturn("ok");

        aspect.enforceQuota(pjp);

        verify(quotaService).checkAndIncrement(TENANT_ID);
        verify(jdbc).update(
            eq("INSERT INTO billing_events(tenant_id, event_type) VALUES (?::uuid, ?)"),
            eq(TENANT_ID),
            eq("verification")
        );
    }

    @Test
    @DisplayName("/verify/request/ paths are skipped — no quota check, no billing event")
    void walletFetchPath_skipped() throws Throwable {
        setupRequest("/verify/request/abc123", TENANT_ID);
        when(pjp.proceed()).thenReturn("jar-payload");

        Object result = aspect.enforceQuota(pjp);

        verifyNoInteractions(quotaService);
        verifyNoInteractions(jdbc);
    }

    @Test
    @DisplayName("Non-metered paths (e.g. /actuator) are skipped entirely")
    void nonMeteredPath_skipped() throws Throwable {
        setupRequest("/actuator/health", TENANT_ID);
        when(pjp.proceed()).thenReturn("UP");

        aspect.enforceQuota(pjp);

        verifyNoInteractions(quotaService);
        verifyNoInteractions(jdbc);
    }

    @Test
    @DisplayName("Unauthenticated request (no TenantContext) is skipped — security filter handles it")
    void unauthenticated_skipped() throws Throwable {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/verify/initiate");
        // No TenantContext attribute set
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(pjp.proceed()).thenReturn("ok");

        try {
            aspect.enforceQuota(pjp);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        verifyNoInteractions(quotaService);
        verifyNoInteractions(jdbc);
    }

    @Test
    @DisplayName("/v1/verifications/ paths are also metered")
    void v1VerificationsPath_isMetered() throws Throwable {
        setupRequest("/v1/verifications/start", TENANT_ID);
        when(pjp.proceed()).thenReturn("ok");

        aspect.enforceQuota(pjp);

        verify(quotaService).checkAndIncrement(TENANT_ID);
        verify(jdbc).update(anyString(), eq(TENANT_ID), eq("verification"));
    }

    // ── Test helpers ──────────────────────────────────────────────────────────

    private void setupRequest(String path, String tenantId) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        TenantContext ctx = new TenantContext(tenantId, "test-slug", "starter", 1000L);
        request.setAttribute(TenantContext.class.getName(), ctx);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
