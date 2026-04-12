/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.SessionExpiredException;
import eu.eudi.verifier.gateway.service.SessionNotFoundException;
import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Integration test for {@link WalletCallbackController}.
 *
 * <p>Uses Testcontainers for a real PostgreSQL instance and MockBeans for
 * {@link PresentationService} (heavy crypto/Stripe dependencies) and
 * {@link JdbcTemplate} as used by the controller's session lookup. All
 * external services (Redis, Stripe, signing key) are disabled or stubbed
 * via {@link DynamicPropertySource}.
 *
 * <p>Covers:
 * <ul>
 *   <li>400 — invalid state (state param doesn't match DB)</li>
 *   <li>404 — unknown transactionId</li>
 *   <li>410 — expired / non-pending session</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@DisplayName("WalletCallbackController — integration tests")
class WalletCallbackControllerIT {

    // ── Testcontainers ────────────────────────────────────────────────────────

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("eudi_test")
        .withUsername("eudi")
        .withPassword("eudi");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        // Disable Redis — no Redis in test environment
        registry.add("spring.data.redis.host", () -> "localhost");
        registry.add("spring.data.redis.port", () -> "6379");
        registry.add("spring.autoconfigure.exclude",
            () -> "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration");

        // Disable Stripe
        registry.add("eudi.verifier.stripe.secret-key", () -> "");
        registry.add("eudi.verifier.stripe.webhook-secret", () -> "");
        registry.add("eudi.verifier.stripe.meter-id", () -> "");

        // Signing key — use dev fallback
        registry.add("eudi.verifier.signing-key-path", () -> "");

        // Bucket4j — disable rate limiting in tests
        registry.add("bucket4j.enabled", () -> "false");
    }

    // ── Spring wiring ─────────────────────────────────────────────────────────

    @LocalServerPort
    int port;

    /**
     * Mock the service — we test controller routing, not the full verification pipeline.
     * PresentationService has heavy dependencies (Stripe, JWS, VpTokenDispatcher) that
     * are irrelevant to controller-layer contract tests.
     */
    @MockBean
    PresentationService presentationService;

    /**
     * Mock JdbcTemplate as used by WalletCallbackController#loadSession.
     * This lets us control what the session lookup returns without needing
     * real session rows in the DB.
     */
    @MockBean
    JdbcTemplate jdbcTemplate;

    // ── Constants ─────────────────────────────────────────────────────────────

    private static final String PENDING_TX_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    private static final String UNKNOWN_TX_ID  = "00000000-0000-0000-0000-000000000099";
    private static final String EXPIRED_TX_ID  = "00000000-0000-0000-0000-000000000001";

    // ── Setup ─────────────────────────────────────────────────────────────────

    @BeforeEach
    void setUp() {
        RestAssured.port = port;

        // Default: unknown transactionId → empty list (session not found)
        when(jdbcTemplate.queryForList(any(String.class), eq(UNKNOWN_TX_ID)))
            .thenReturn(Collections.emptyList());

        // Pending session with state = "pending"
        when(jdbcTemplate.queryForList(any(String.class), eq(PENDING_TX_ID)))
            .thenReturn(List.of(Map.of(
                "nonce", "test-nonce-abc123",
                "state", "pending"
            )));

        // Expired / completed session
        when(jdbcTemplate.queryForList(any(String.class), eq(EXPIRED_TX_ID)))
            .thenReturn(List.of(Map.of(
                "nonce", "test-nonce-expired",
                "state", "expired"
            )));

        // PresentationService behaviour for the expired session (belt-and-suspenders)
        when(presentationService.walletResponseCallback(eq(EXPIRED_TX_ID), any(), any()))
            .thenThrow(new SessionExpiredException("Session " + EXPIRED_TX_ID + " has expired"));

        // PresentationService behaviour for the unknown session
        when(presentationService.walletResponseCallback(eq(UNKNOWN_TX_ID), any(), any()))
            .thenThrow(new SessionNotFoundException("Session not found: " + UNKNOWN_TX_ID));
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /verify/callback/{id} — unknown transactionId returns 404")
    void unknownTransactionId_returns404() {
        given()
            .contentType("application/x-www-form-urlencoded")
            .formParam("vp_token", "eyJhbGciOiJFUzI1NiJ9.test.signature")
            .formParam("state", "pending")
        .when()
            .post("/verify/callback/{id}", UNKNOWN_TX_ID)
        .then()
            .statusCode(404);
    }

    @Test
    @DisplayName("POST /verify/callback/{id} — state mismatch returns 400 with INVALID_STATE")
    void stateMismatch_returns400() {
        given()
            .contentType("application/x-www-form-urlencoded")
            .formParam("vp_token", "eyJhbGciOiJFUzI1NiJ9.test.signature")
            .formParam("state", "wrong-state-value")
        .when()
            .post("/verify/callback/{id}", PENDING_TX_ID)
        .then()
            .statusCode(400)
            .body("error", equalTo("INVALID_STATE"));
    }

    @Test
    @DisplayName("POST /verify/callback/{id} — expired session returns 410")
    void expiredSession_returns410() {
        given()
            .contentType("application/x-www-form-urlencoded")
            .formParam("vp_token", "eyJhbGciOiJFUzI1NiJ9.test.signature")
            .formParam("state", "expired")   // matches the DB state so passes guard
        .when()
            .post("/verify/callback/{id}", EXPIRED_TX_ID)
        .then()
            .statusCode(410);
    }

    @Test
    @DisplayName("POST /verify/callback/{id} — missing vp_token returns 400")
    void missingVpToken_returns400() {
        given()
            .contentType("application/x-www-form-urlencoded")
            .formParam("state", "pending")
            // vp_token intentionally omitted → Spring binds it as null/missing
        .when()
            .post("/verify/callback/{id}", PENDING_TX_ID)
        .then()
            .statusCode(400);
    }
}
