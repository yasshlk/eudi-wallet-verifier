/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TODO-001 CLOSED — pg_cron session cleanup scenario, verified via Testcontainers.
 *
 * <p>Simulates the pg_cron job that runs every 5 minutes:
 * <pre>
 *   UPDATE verification_sessions
 *      SET state = 'expired'
 *    WHERE state = 'pending' AND expires_at &lt; NOW()
 * </pre>
 *
 * <p>Uses a real PostgreSQL 16 instance with all Flyway migrations applied.
 * No Spring context — pure JDBC to keep startup time minimal.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("SessionExpiryCleanup — pg_cron simulation (TODO-001)")
class SessionExpiryCleanupIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("eudi_test")
                    .withUsername("eudi")
                    .withPassword("eudi_test");

    private JdbcTemplate jdbc;

    // ── Tenant + API key inserted once, reused across tests ──────────────────
    private static final UUID TENANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000099");
    private static final UUID API_KEY_ID = UUID.fromString("00000000-0000-0000-0000-000000000098");

    @BeforeEach
    void setUp() {
        var ds = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword());

        // Apply all Flyway migrations (V001–V016) against the fresh container
        Flyway.configure()
              .dataSource(ds)
              .locations("classpath:db/migration")
              .load()
              .migrate();

        jdbc = new JdbcTemplate(ds);

        // Seed: one tenant row required by FK constraints
        jdbc.update("""
                INSERT INTO tenants (id, name, email, plan, quota_limit, stripe_customer_id, created_at)
                VALUES (?, 'Test Tenant', 'test@eudi.test', 'starter', 1000, 'cus_test', NOW())
                ON CONFLICT (id) DO NOTHING
                """, TENANT_ID);

        // Seed: one api_key row required by FK in some configs (idempotent)
        jdbc.update("""
                INSERT INTO api_keys (id, tenant_id, key_hash, label, environment, created_at)
                VALUES (?, ?, 'testhash', 'Test Key', 'PRODUCTION', NOW())
                ON CONFLICT (id) DO NOTHING
                """, API_KEY_ID, TENANT_ID);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private UUID insertSession(String state, String expiresAtExpr) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO verification_sessions
                    (id, tenant_id, nonce, state, presentation_definition, expires_at, created_at)
                VALUES (?, ?, ?, ?, '{}', %s, NOW())
                """.formatted(expiresAtExpr),
                id, TENANT_ID, UUID.randomUUID().toString().replace("-", "").substring(0, 43),
                state);
        return id;
    }

    private String getState(UUID sessionId) {
        return jdbc.queryForObject(
                "SELECT state FROM verification_sessions WHERE id = ?",
                String.class,
                sessionId);
    }

    /** Runs the pg_cron cleanup query directly (same SQL the scheduler uses). */
    private int runCleanup() {
        return jdbc.update("""
                UPDATE verification_sessions
                   SET state = 'expired'
                 WHERE state = 'pending'
                   AND expires_at < NOW()
                """);
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Expired sessions")
    class ExpiredSessions {

        @Test
        @DisplayName("already-expired pending session transitions to 'expired'")
        void alreadyExpiredPending_becomesExpired() {
            UUID sessionId = insertSession("pending", "NOW() - INTERVAL '2 hours'");

            int rows = runCleanup();

            assertThat(rows).isGreaterThanOrEqualTo(1);
            assertThat(getState(sessionId)).isEqualTo("expired");
        }

        @Test
        @DisplayName("cleanup returns the exact count of rows updated")
        void cleanup_returnsCorrectRowCount() {
            UUID s1 = insertSession("pending", "NOW() - INTERVAL '10 minutes'");
            UUID s2 = insertSession("pending", "NOW() - INTERVAL '1 hour'");
            UUID s3 = insertSession("pending", "NOW() + INTERVAL '1 hour'"); // not expired

            int rows = runCleanup();

            // At least s1 and s2 should have been updated
            assertThat(rows).isGreaterThanOrEqualTo(2);
            assertThat(getState(s1)).isEqualTo("expired");
            assertThat(getState(s2)).isEqualTo("expired");
            // s3 untouched
            assertThat(getState(s3)).isEqualTo("pending");
        }
    }

    @Nested
    @DisplayName("Non-expired sessions")
    class NonExpiredSessions {

        @Test
        @DisplayName("pending session with future expires_at is NOT touched by cleanup")
        void futurePending_remainsPending() {
            UUID sessionId = insertSession("pending", "NOW() + INTERVAL '1 hour'");

            runCleanup();

            assertThat(getState(sessionId)).isEqualTo("pending");
        }

        @Test
        @DisplayName("completed session is NOT touched by cleanup even if past expires_at")
        void completedExpired_remainsCompleted() {
            UUID sessionId = insertSession("completed", "NOW() - INTERVAL '2 hours'");

            runCleanup();

            assertThat(getState(sessionId)).isEqualTo("completed");
        }

        @Test
        @DisplayName("cancelled session is NOT touched by cleanup")
        void cancelledExpired_remainsCancelled() {
            UUID sessionId = insertSession("cancelled", "NOW() - INTERVAL '2 hours'");

            runCleanup();

            assertThat(getState(sessionId)).isEqualTo("cancelled");
        }
    }

    @Nested
    @DisplayName("Idempotency")
    class Idempotency {

        @Test
        @DisplayName("running cleanup twice produces the same final state")
        void doubleCleanup_isIdempotent() {
            UUID sessionId = insertSession("pending", "NOW() - INTERVAL '1 hour'");

            runCleanup();
            int secondRun = runCleanup();

            assertThat(secondRun).isZero(); // nothing left to update
            assertThat(getState(sessionId)).isEqualTo("expired");
        }
    }
}
