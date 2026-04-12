package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.service.StripeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.*;

/**
 * Admin API for tenant lifecycle management.
 *
 * <p>All routes require the {@code X-Admin-Key} header (enforced by {@link
 * eu.eudi.verifier.gateway.security.AdminAuthFilter}). Operations are intentional
 * and auditable — soft-delete is used rather than hard-delete for DORA compliance.
 */
@RestController
@RequestMapping("/admin/tenants")
public class AdminTenantController {

    private static final Logger log = LoggerFactory.getLogger(AdminTenantController.class);

    private final JdbcTemplate jdbc;
    private final StripeService stripeService;

    public AdminTenantController(JdbcTemplate jdbc, StripeService stripeService) {
        this.jdbc = jdbc;
        this.stripeService = stripeService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listTenants(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(required = false) String planName,
            @RequestParam(required = false) String search) {

        var conditions = new ArrayList<String>();
        var params = new ArrayList<Object>();
        conditions.add("deleted_at IS NULL");

        if ("active".equals(status)) conditions.add("suspended_at IS NULL");
        else if ("suspended".equals(status)) conditions.add("suspended_at IS NOT NULL");

        if (planName != null && !planName.isBlank()) {
            conditions.add("plan_name = ?");
            params.add(planName);
        }
        if (search != null && !search.isBlank()) {
            conditions.add("(name ILIKE ? OR email ILIKE ?)");
            params.add("%" + search + "%");
            params.add("%" + search + "%");
        }

        String where = String.join(" AND ", conditions);
        int offset = page * size;

        var rows = jdbc.queryForList(
            "SELECT id, name, email, plan_name, suspended_at, stripe_customer_id, created_at " +
            "FROM tenants WHERE " + where + " ORDER BY created_at DESC LIMIT ? OFFSET ?",
            concat(params, size, offset));

        Long total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tenants WHERE " + where, params.toArray(), Long.class);

        return ResponseEntity.ok(Map.of(
            "content", rows,
            "totalElements", total != null ? total : 0,
            "page", page,
            "size", size
        ));
    }

    @GetMapping("/{tenantId}")
    public ResponseEntity<Map<String, Object>> getTenant(@PathVariable String tenantId) {
        var rows = jdbc.queryForList(
            "SELECT * FROM tenants WHERE id = ?::uuid AND deleted_at IS NULL", tenantId);
        if (rows.isEmpty()) return ResponseEntity.notFound().build();

        var tenant = new HashMap<>(rows.get(0));

        // API keys — last 4 chars of hash for display
        var keys = jdbc.queryForList("""
            SELECT id, label, RIGHT(key_hash, 4) AS last4, created_at, revoked_at, last_used_at
            FROM api_keys WHERE tenant_id = ?::uuid ORDER BY created_at DESC
            """, tenantId);
        tenant.put("apiKeys", keys);

        // Session counts by state
        var sessions = jdbc.queryForList("""
            SELECT state, COUNT(*) as count FROM verification_sessions
            WHERE tenant_id = ?::uuid GROUP BY state
            """, tenantId);
        tenant.put("sessionCounts", sessions);

        // Last 3 invoices
        var invoices = jdbc.queryForList("""
            SELECT stripe_invoice_id, amount_cents, status, period_start, created_at
            FROM invoices WHERE tenant_id = ?::uuid ORDER BY created_at DESC LIMIT 3
            """, tenantId);
        tenant.put("recentInvoices", invoices);

        // Last 10 audit log entries
        var audit = jdbc.queryForList("""
            SELECT event_type, created_at, actor FROM audit_log
            WHERE tenant_id = ?::uuid ORDER BY created_at DESC LIMIT 10
            """, tenantId);
        tenant.put("auditLog", audit);

        return ResponseEntity.ok(tenant);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createTenant(
            @RequestBody CreateTenantRequest body) {

        String tenantId = UUID.randomUUID().toString();
        String rawKey = generateApiKey();
        String keyHash = hashKey(rawKey);
        String planName = body.planName() != null ? body.planName() : "starter";
        int monthlyQuota = body.monthlyQuota() != null ? body.monthlyQuota() : 1000;

        jdbc.update("""
            INSERT INTO tenants (id, name, email, plan_name, monthly_quota)
            VALUES (?::uuid, ?, ?, ?, ?)
            """, tenantId, body.companyName(), body.email(), planName, monthlyQuota);

        String keyId = UUID.randomUUID().toString();
        String keyPrefix = rawKey.substring(0, Math.min(8, rawKey.length()));
        jdbc.update("""
            INSERT INTO api_keys (id, tenant_id, key_hash, key_prefix, label)
            VALUES (?::uuid, ?::uuid, ?, ?, 'Default')
            """, keyId, tenantId, keyHash, keyPrefix);

        // Create Stripe customer (non-fatal if Stripe is not configured)
        String stripeCustomerId = null;
        try {
            var result = stripeService.createCustomerAndSubscription(
                tenantId, body.email(), body.companyName(), planName);
            stripeCustomerId = result.stripeCustomerId();
            if (stripeCustomerId != null) {
                jdbc.update(
                    "UPDATE tenants SET stripe_customer_id = ?, stripe_subscription_id = ? WHERE id = ?::uuid",
                    stripeCustomerId, result.subscriptionId(), tenantId);
            }
        } catch (Exception e) {
            log.warn("Stripe customer creation failed for tenant {}: {}", tenantId, e.getMessage());
        }

        log.info("Admin: tenant created id={} plan={}", tenantId, planName);

        return ResponseEntity.status(201).body(Map.of(
            "tenantId", tenantId,
            "rawApiKey", rawKey,
            "stripeCustomerId", stripeCustomerId != null ? stripeCustomerId : ""
        ));
    }

    @PatchMapping("/{tenantId}")
    public ResponseEntity<Void> updateTenant(
            @PathVariable String tenantId,
            @RequestBody UpdateTenantRequest body) {

        if (Boolean.TRUE.equals(body.suspended())) {
            String reason = body.suspendedReason() != null ? body.suspendedReason() : "admin_action";
            jdbc.update("""
                UPDATE tenants SET suspended_at = NOW(), suspended_reason = ?
                WHERE id = ?::uuid
                """, reason, tenantId);
        } else if (Boolean.FALSE.equals(body.suspended())) {
            jdbc.update("""
                UPDATE tenants SET suspended_at = NULL, suspended_reason = NULL
                WHERE id = ?::uuid
                """, tenantId);
        }
        if (body.planName() != null) {
            jdbc.update("UPDATE tenants SET plan_name = ? WHERE id = ?::uuid",
                body.planName(), tenantId);
        }
        if (body.monthlyQuota() != null) {
            jdbc.update("UPDATE tenants SET monthly_quota = ? WHERE id = ?::uuid",
                body.monthlyQuota(), tenantId);
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{tenantId}")
    public ResponseEntity<Void> deleteTenant(@PathVariable String tenantId) {
        jdbc.update("UPDATE tenants SET deleted_at = NOW() WHERE id = ?::uuid", tenantId);
        jdbc.update(
            "UPDATE api_keys SET revoked_at = NOW() WHERE tenant_id = ?::uuid AND revoked_at IS NULL",
            tenantId);
        log.info("Admin: tenant soft-deleted id={}", tenantId);
        return ResponseEntity.noContent().build();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String generateApiKey() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return "sk_live_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashKey(String rawKey) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private Object[] concat(List<Object> list, Object... more) {
        var result = new ArrayList<>(list);
        result.addAll(Arrays.asList(more));
        return result.toArray();
    }

    public record CreateTenantRequest(
        String companyName,
        String email,
        String planName,
        Integer monthlyQuota
    ) {}

    public record UpdateTenantRequest(
        String planName,
        Integer monthlyQuota,
        Boolean suspended,
        String suspendedReason
    ) {}
}
