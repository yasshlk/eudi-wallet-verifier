package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.QuotaService;
import eu.eudi.verifier.gateway.service.StripeService;
import eu.eudi.verifier.gateway.service.StripeService.CostBreakdown;
import eu.eudi.verifier.gateway.service.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Billing REST endpoints — tenant-scoped, authenticated via API key.
 *
 * <p>Exposes current usage, daily snapshots, invoice history, and subscription
 * creation. All endpoints require a valid {@code X-API-Key} header.
 */
@RestController
@RequestMapping("/v1/billing")
public class BillingController {

    private static final Logger log = LoggerFactory.getLogger(BillingController.class);

    private final ApiKeyResolver apiKeyResolver;
    private final QuotaService quotaService;
    private final StripeService stripeService;
    private final JdbcTemplate jdbc;

    public BillingController(
            ApiKeyResolver apiKeyResolver,
            QuotaService quotaService,
            StripeService stripeService,
            JdbcTemplate jdbc) {
        this.apiKeyResolver = apiKeyResolver;
        this.quotaService = quotaService;
        this.stripeService = stripeService;
        this.jdbc = jdbc;
    }

    /** Current billing period cost breakdown. */
    @GetMapping("/usage")
    public ResponseEntity<CostBreakdown> getCurrentUsage(
            @RequestHeader("X-API-Key") String apiKey) {

        var tenant = resolve(apiKey);
        long callCount = quotaService.getCurrentCount(tenant.tenantId());
        String planName = loadPlanName(tenant.tenantId());
        var breakdown = stripeService.calculateCostBreakdown(planName, (int) callCount);
        return ResponseEntity.ok(breakdown);
    }

    /** Daily usage snapshots for the requested month (defaults to current month). */
    @GetMapping("/usage/daily")
    public ResponseEntity<List<Map<String, Object>>> getDailyUsage(
            @RequestHeader("X-API-Key") String apiKey,
            @RequestParam(defaultValue = "0") int year,
            @RequestParam(defaultValue = "0") int month) {

        var tenant = resolve(apiKey);
        LocalDate now = LocalDate.now();
        int y = year > 0 ? year : now.getYear();
        int m = month > 0 ? month : now.getMonthValue();

        var rows = jdbc.queryForList("""
            SELECT day, call_count, cost_cents
            FROM usage_snapshots
            WHERE tenant_id = ?::uuid AND year = ? AND month = ?
            ORDER BY day
            """, tenant.tenantId(), y, m);
        return ResponseEntity.ok(rows);
    }

    /** Last 12 invoices for this tenant. */
    @GetMapping("/invoices")
    public ResponseEntity<List<Map<String, Object>>> getInvoices(
            @RequestHeader("X-API-Key") String apiKey) {

        var tenant = resolve(apiKey);
        var invoices = jdbc.queryForList("""
            SELECT id, stripe_invoice_id, amount_cents, currency, status,
                   period_start, period_end, invoice_pdf_url, hosted_invoice_url, created_at
            FROM invoices
            WHERE tenant_id = ?::uuid
            ORDER BY created_at DESC
            LIMIT 12
            """, tenant.tenantId());
        return ResponseEntity.ok(invoices);
    }

    /** Initiate a Stripe subscription for this tenant. */
    @PostMapping("/subscription")
    public ResponseEntity<StripeService.StripeOnboardResult> createSubscription(
            @RequestHeader("X-API-Key") String apiKey,
            @RequestBody SubscriptionRequest body) {

        var tenant = resolve(apiKey);
        var result = stripeService.createCustomerAndSubscription(
            tenant.tenantId(), body.email(), body.companyName(), body.planName());
        return ResponseEntity.ok(result);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private TenantContext resolve(String apiKey) {
        return apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new UnauthorizedException("Invalid API key"));
    }

    private String loadPlanName(String tenantId) {
        try {
            var rows = jdbc.queryForList(
                "SELECT plan_name FROM tenants WHERE id = ?::uuid", tenantId);
            if (!rows.isEmpty() && rows.get(0).get("plan_name") != null) {
                return rows.get(0).get("plan_name").toString();
            }
        } catch (Exception e) {
            log.warn("Could not load plan_name for tenant {}", tenantId);
        }
        return "starter";
    }

    public record SubscriptionRequest(String email, String companyName, String planName) {}
}
