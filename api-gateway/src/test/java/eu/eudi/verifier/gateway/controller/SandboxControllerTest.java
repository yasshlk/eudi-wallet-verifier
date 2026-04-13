/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.SessionNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link SandboxController}.
 *
 * <p>No Spring context — pure Mockito. Tests verify:
 * <ul>
 *   <li>PRODUCTION key → 403</li>
 *   <li>SANDBOX key + unknown session → 404</li>
 *   <li>SANDBOX key + scenario=expired → 410</li>
 * </ul>
 */
@DisplayName("SandboxController — simulate endpoint")
class SandboxControllerTest {

    private PresentationService presentationService;
    private JdbcTemplate jdbc;
    private SandboxController controller;

    @BeforeEach
    void setUp() {
        TenantContext.clear();  // ensure clean ThreadLocal state regardless of test ordering
        presentationService = mock(PresentationService.class);
        jdbc = mock(JdbcTemplate.class);
        controller = new SandboxController(presentationService, new eu.eudi.verifier.gateway.service.MetricsService(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()), jdbc);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    // ── PRODUCTION key → 403 ──────────────────────────────────────────────────

    @Test
    @DisplayName("PRODUCTION key → simulate returns 403 SANDBOX_ONLY")
    void productionKey_simulate_returns403() {
        TenantContext.setEnvironment("PRODUCTION");

        ResponseEntity<?> response = controller.simulate("some-session-id", "success");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertBodyContains(response, "SANDBOX_ONLY");
        verifyNoInteractions(presentationService);
        verifyNoInteractions(jdbc);
    }

    @Test
    @DisplayName("no environment set → simulate returns 403")
    void noEnvironment_simulate_returns403() {
        // environment ThreadLocal is null — not SANDBOX
        ResponseEntity<?> response = controller.simulate("some-session-id", "success");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // ── SANDBOX key + unknown session → 404 ───────────────────────────────────

    @Test
    @DisplayName("SANDBOX key + unknown session + scenario=success → 404")
    void sandbox_unknownSession_returns404() {
        TenantContext.setEnvironment("SANDBOX");
        TenantContext.setTenantId("tenant-sandbox-test");

        when(presentationService.walletResponseCallback(anyString(), anyString(), isNull()))
            .thenThrow(new SessionNotFoundException("Session not found: unknown-session"));

        ResponseEntity<?> response = controller.simulate("unknown-session", "success");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertBodyContains(response, "SESSION_NOT_FOUND");
    }

    // ── SANDBOX key + expired scenario → 410 ──────────────────────────────────

    @Test
    @DisplayName("SANDBOX key + scenario=expired → force-expires session and returns 410")
    void sandbox_expiredScenario_returns410() {
        TenantContext.setEnvironment("SANDBOX");
        TenantContext.setTenantId("tenant-sandbox-test");

        // Mock the UPDATE to return 1 row affected
        when(jdbc.update(anyString(), (Object) any())).thenReturn(1);

        ResponseEntity<?> response = controller.simulate("valid-session-id", "expired");

        assertEquals(HttpStatus.GONE, response.getStatusCode());
        assertBodyContains(response, "SESSION_EXPIRED");
        // Verify that presentation service was NOT called for expired scenario
        verifyNoInteractions(presentationService);
    }

    @Test
    @DisplayName("SANDBOX key + scenario=expired + no session row → 404")
    void sandbox_expiredScenario_noRow_returns404() {
        TenantContext.setEnvironment("SANDBOX");
        TenantContext.setTenantId("tenant-sandbox-test");

        // Mock UPDATE returning 0 rows (session does not exist)
        when(jdbc.update(anyString(), (Object) any())).thenReturn(0);

        ResponseEntity<?> response = controller.simulate("missing-session", "expired");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertBodyContains(response, "SESSION_NOT_FOUND");
    }

    // ── Invalid scenario → 400 ────────────────────────────────────────────────

    @Test
    @DisplayName("SANDBOX key + unknown scenario → 400 INVALID_SCENARIO")
    void sandbox_invalidScenario_returns400() {
        TenantContext.setEnvironment("SANDBOX");

        ResponseEntity<?> response = controller.simulate("session-id", "unknown_scenario");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertBodyContains(response, "INVALID_SCENARIO");
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private void assertBodyContains(ResponseEntity<?> response, String key) {
        assertNotNull(response.getBody(), "Response body must not be null");
        assertTrue(response.getBody() instanceof Map,
            "Response body must be a Map, was: " + response.getBody().getClass());
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertTrue(body.containsKey("error"),
            "Response body must contain 'error' key. Actual: " + body);
        assertEquals(key, body.get("error"),
            "Expected error=" + key + " but got: " + body.get("error"));
    }
}
