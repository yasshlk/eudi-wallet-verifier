package eu.eudi.verifier.gateway.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Admin usage analytics — platform-wide aggregates and per-tenant daily breakdowns.
 *
 * <p>All routes require {@code X-Admin-Key} (enforced by {@link
 * eu.eudi.verifier.gateway.security.AdminAuthFilter}).
 */
@RestController
@RequestMapping("/admin/usage")
public class AdminUsageController {

    private final JdbcTemplate jdbc;

    public AdminUsageController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Platform-wide summary: tenant counts and today's top tenants by call volume. */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Long total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tenants WHERE deleted_at IS NULL", Long.class);
        Long active = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tenants WHERE deleted_at IS NULL AND suspended_at IS NULL",
            Long.class);
        Long suspended = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tenants WHERE deleted_at IS NULL AND suspended_at IS NOT NULL",
            Long.class);

        LocalDate now = LocalDate.now();
        var topTenants = jdbc.queryForList("""
            SELECT t.id, t.name, COALESCE(s.call_count, 0) as call_count
            FROM tenants t
            LEFT JOIN usage_snapshots s ON s.tenant_id = t.id
                AND s.year = ? AND s.month = ? AND s.day = ?
            WHERE t.deleted_at IS NULL
            ORDER BY call_count DESC LIMIT 10
            """, now.getYear(), now.getMonthValue(), now.getDayOfMonth());

        return ResponseEntity.ok(Map.of(
            "totalTenants", total != null ? total : 0,
            "activeTenants", active != null ? active : 0,
            "suspendedTenants", suspended != null ? suspended : 0,
            "topTenantsByUsage", topTenants
        ));
    }

    /** Daily usage snapshots for a specific tenant and month. */
    @GetMapping("/tenants/{tenantId}/daily")
    public ResponseEntity<List<Map<String, Object>>> getDailyUsage(
            @PathVariable String tenantId,
            @RequestParam(defaultValue = "0") int year,
            @RequestParam(defaultValue = "0") int month) {

        LocalDate now = LocalDate.now();
        int y = year > 0 ? year : now.getYear();
        int m = month > 0 ? month : now.getMonthValue();

        var rows = jdbc.queryForList("""
            SELECT day, call_count, cost_cents FROM usage_snapshots
            WHERE tenant_id = ?::uuid AND year = ? AND month = ?
            ORDER BY day
            """, tenantId, y, m);
        return ResponseEntity.ok(rows);
    }
}
