package eu.eudi.verifier.gateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Captures daily usage snapshots for all active tenants at 23:55 each day.
 *
 * <p>Reads the current call count from {@code quota_counters} (the Postgres mirror
 * of Redis) and writes an idempotent row to {@code usage_snapshots}. These snapshots
 * power the billing dashboard charts without hitting the live counter tables.
 */
@Component
public class UsageSnapshotScheduler {

    private static final Logger log = LoggerFactory.getLogger(UsageSnapshotScheduler.class);
    private static final DateTimeFormatter YEAR_MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final JdbcTemplate jdbc;
    private final StripeService stripeService;

    public UsageSnapshotScheduler(JdbcTemplate jdbc, StripeService stripeService) {
        this.jdbc = jdbc;
        this.stripeService = stripeService;
    }

    @Scheduled(cron = "0 55 23 * * *")
    public void captureDaily() {
        LocalDate today = LocalDate.now();
        String yearMonth = YearMonth.now().format(YEAR_MONTH_FMT);

        var tenants = jdbc.queryForList(
            "SELECT id, plan_name FROM tenants WHERE deleted_at IS NULL AND suspended_at IS NULL");

        int captured = 0;
        for (var tenant : tenants) {
            try {
                String tenantId = tenant.get("id").toString();
                String planName = tenant.get("plan_name") != null
                    ? tenant.get("plan_name").toString() : "starter";

                // Read call count from quota_counters (Postgres mirror of Redis)
                var countRows = jdbc.queryForList("""
                    SELECT count FROM quota_counters
                    WHERE tenant_id = ?::uuid AND year_month = ?
                    """, tenantId, yearMonth);

                int callCount = countRows.isEmpty() ? 0
                    : ((Number) countRows.get(0).get("count")).intValue();

                var breakdown = stripeService.calculateCostBreakdown(planName, callCount);

                jdbc.update("""
                    INSERT INTO usage_snapshots (tenant_id, year, month, day, call_count, cost_cents)
                    VALUES (?::uuid, ?, ?, ?, ?, ?)
                    ON CONFLICT (tenant_id, year, month, day) DO UPDATE SET
                        call_count = EXCLUDED.call_count,
                        cost_cents = EXCLUDED.cost_cents,
                        captured_at = NOW()
                    """,
                    tenantId,
                    today.getYear(),
                    today.getMonthValue(),
                    today.getDayOfMonth(),
                    callCount,
                    breakdown.totalCostCents());
                captured++;
            } catch (Exception e) {
                log.warn("Snapshot failed for tenant {}: {}", tenant.get("id"), e.getMessage());
            }
        }
        log.info("Daily usage snapshots captured for {} tenants on {}", captured, today);
    }
}
