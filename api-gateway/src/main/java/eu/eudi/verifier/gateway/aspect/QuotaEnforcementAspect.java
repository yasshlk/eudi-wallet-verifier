package eu.eudi.verifier.gateway.aspect;

import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.MetricsService;
import eu.eudi.verifier.gateway.service.QuotaExceededException;
import eu.eudi.verifier.gateway.service.QuotaService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * AOP aspect that enforces per-tenant quota on verification endpoints.
 *
 * <p>Intercepts all {@code @RestController} methods in the {@code controller} package
 * and applies quota enforcement only for paths under {@code /verify/} or
 * {@code /v1/verifications/}. Wallet-facing JAR-fetch paths ({@code /verify/request/**})
 * are explicitly excluded — they must never be quota-charged.
 *
 * <p>On quota exhaustion a {@link QuotaExceededException} is re-thrown so that
 * {@code GlobalExceptionHandler} can return HTTP 429. On success a
 * {@code billing_events} row is written for audit/billing reconciliation.
 */
@Aspect
@Component
public class QuotaEnforcementAspect {

    private static final Logger log = LoggerFactory.getLogger(QuotaEnforcementAspect.class);

    private static final String BILLING_INSERT =
        "INSERT INTO billing_events(tenant_id, event_type) VALUES (?::uuid, ?)";

    private final QuotaService quotaService;
    private final JdbcTemplate jdbc;
    private final MetricsService metricsService;

    public QuotaEnforcementAspect(QuotaService quotaService, JdbcTemplate jdbc, MetricsService metricsService) {
        this.quotaService = quotaService;
        this.jdbc = jdbc;
        this.metricsService = metricsService;
    }

    @Around("@within(org.springframework.web.bind.annotation.RestController) && " +
            "execution(* eu.eudi.verifier.gateway.controller.*Controller.*(..))")
    public Object enforceQuota(ProceedingJoinPoint pjp) throws Throwable {
        String path = resolveRequestPath();

        // Only enforce on metered verification paths
        if (!isMeteredPath(path)) {
            return pjp.proceed();
        }

        // Skip wallet JAR-fetch paths — these are wallet-facing, not verifier-initiated
        if (isWalletFetchPath(path)) {
            return pjp.proceed();
        }

        String tenantId = resolveTenantId();
        if (tenantId == null) {
            // Unauthenticated request — let security filters handle it
            return pjp.proceed();
        }

        try {
            quotaService.checkAndIncrement(tenantId);
        } catch (QuotaExceededException ex) {
            log.warn("Quota exceeded: tenant={} path={}", tenantId, path);
            metricsService.recordQuotaExceeded(tenantId);
            throw ex;
        }

        Object result = pjp.proceed();

        // Record billing event asynchronously-safe (JdbcTemplate is thread-safe)
        try {
            jdbc.update(BILLING_INSERT, tenantId, "verification");
        } catch (Exception ex) {
            // Never let billing audit failure affect the verification response
            log.error("Failed to write billing_event for tenant={}: {}", tenantId, ex.getMessage());
        }

        return result;
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String resolveRequestPath() {
        ServletRequestAttributes attrs =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "";
        }
        return attrs.getRequest().getRequestURI();
    }

    private boolean isMeteredPath(String path) {
        return path != null &&
            (path.startsWith("/verify/") || path.startsWith("/v1/verifications/"));
    }

    /**
     * Wallet-fetch paths serve the JAR (JSON Authorization Request) to the wallet.
     * These must never trigger quota — only the initiating verifier call should be charged.
     */
    private boolean isWalletFetchPath(String path) {
        return path != null && path.startsWith("/verify/request/");
    }

    private String resolveTenantId() {
        ServletRequestAttributes attrs =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        Object ctx = attrs.getRequest().getAttribute(TenantContext.class.getName());
        if (ctx instanceof TenantContext tenantContext) {
            return tenantContext.tenantId();
        }
        return null;
    }
}
