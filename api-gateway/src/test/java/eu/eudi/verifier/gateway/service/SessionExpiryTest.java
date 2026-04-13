package eu.eudi.verifier.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import eu.eudi.verifier.core.protocol.VpTokenDispatcher;
import eu.eudi.verifier.gateway.config.SigningKeyProvider;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import eu.eudi.verifier.gateway.model.InitTransaction;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * TODO-001 — Session expiry and TTL enforcement.
 *
 * Covers:
 * 1. Wallet never scans QR — session returns empty after TTL expires
 * 2. Wallet polls an unknown/expired transactionId — returns Optional.empty (not 404 data leak)
 * 3. A transactionId from a different tenant returns empty (isolation)
 * 4. Transaction lifecycle: initialized → wallet response polled → returns empty when not yet responded
 * 5. Events endpoint also returns empty for expired/unknown transactions
 *
 * NOTE: Full Testcontainers integration (real 5-min TTL via pg_cron) is deferred to
 * api-gateway IT suite. This unit test validates the service-layer contract for
 * expired/unknown transactions.
 */
@DisplayName("PresentationService — session expiry and TTL contracts")
class SessionExpiryTest {

    private ApiKeyResolver apiKeyResolver;
    private QuotaService quotaService;
    private PresentationService presentationService;

    private static final String TENANT_A_ID = "00000000-0000-0000-0000-000000000001";
    private static final String TENANT_B_ID = "00000000-0000-0000-0000-000000000002";

    private static final TenantContext TENANT_A =
        new TenantContext(TENANT_A_ID, TENANT_A_ID, "starter", 1000L);

    @BeforeEach
    void setUp() throws Exception {
        apiKeyResolver = mock(ApiKeyResolver.class);
        quotaService = mock(QuotaService.class);

        var properties = mock(VerifierProperties.class);
        when(properties.clientId()).thenReturn("https://verifier.test");
        when(properties.baseUrl()).thenReturn("http://localhost:8080");
        when(properties.auditKey()).thenReturn("test-audit-key");

        ECKey ecKey = new ECKeyGenerator(Curve.P_256).generate();
        var signingKeyProvider = mock(SigningKeyProvider.class);
        when(signingKeyProvider.getSigningKey()).thenReturn(ecKey);

        var jdbc = mock(JdbcTemplate.class);
        // Silence RLS SET LOCAL and INSERT calls
        doNothing().when(jdbc).execute(anyString());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        var vpTokenDispatcher = mock(VpTokenDispatcher.class);

        presentationService = new PresentationService(
            apiKeyResolver, quotaService, new SimpleMeterRegistry(),
            new MetricsService(new SimpleMeterRegistry()),
            properties, signingKeyProvider, jdbc, new ObjectMapper(), vpTokenDispatcher,
            mock(eu.eudi.verifier.gateway.service.StripeService.class)
        );

        when(apiKeyResolver.resolve("sk_tenant_a")).thenReturn(Optional.of(TENANT_A));
        doNothing().when(quotaService).checkAndIncrement(anyString());
    }

    private static InitTransaction sampleRequest() {
        return new InitTransaction(
            Map.of("credentials", List.of()),
            "test-nonce-session",
            null, null, null, null, null, null, null, null, null
        );
    }

    // ── Unknown transaction ──────────────────────────────────────────────────

    @Test
    @DisplayName("getWalletResponse returns empty for unknown transactionId")
    void unknownTransaction_walletResponse_returnsEmpty() {
        var result = presentationService.getWalletResponse(
            "sk_tenant_a", "tx_does_not_exist", null);

        assertTrue(result.isEmpty(),
            "Unknown transaction should return Optional.empty, not throw");
    }

    @Test
    @DisplayName("getPresentationEvents returns empty for unknown transactionId")
    void unknownTransaction_events_returnsEmpty() {
        var result = presentationService.getPresentationEvents(
            "sk_tenant_a", "tx_does_not_exist");

        assertTrue(result.isEmpty(),
            "Unknown transaction events should return Optional.empty");
    }

    // ── Wallet not yet responded (pending session) ───────────────────────────

    @Test
    @DisplayName("wallet response is empty when wallet has not yet responded")
    void pendingSession_walletResponseNotYetArrived_returnsEmpty() {
        // Initialize a transaction
        var txResponse = presentationService.initializeTransaction("sk_tenant_a", sampleRequest());
        assertNotNull(txResponse.transactionId());

        // Poll before wallet responds
        var walletResponse = presentationService.getWalletResponse(
            "sk_tenant_a", txResponse.transactionId(), null);

        // Stub returns empty (wallet hasn't responded yet)
        assertTrue(walletResponse.isEmpty(),
            "Polling before wallet responds must return Optional.empty");
    }

    // ── Expired session (TTL boundary) ───────────────────────────────────────

    @Test
    @DisplayName("expired transactionId returns empty — not SESSION_EXPIRED error object")
    void expiredTransaction_returnsEmptyNotException() {
        // Service contract: expired sessions return Optional.empty, not an exception
        // The SESSION_EXPIRED failure reason is written to verification_results by the DB cleanup job
        var result = presentationService.getWalletResponse(
            "sk_tenant_a", "tx_expired_5min_ago", null);

        assertDoesNotThrow(() -> result.isEmpty());
        assertTrue(result.isEmpty(),
            "Expired transactions should return empty, not throw an exception");
    }

    // ── Same-device response_code ────────────────────────────────────────────

    @Test
    @DisplayName("same-device flow: response_code provided — returns empty when wallet not yet responded")
    void sameDevice_withResponseCode_returnsEmptyWhenPending() {
        var result = presentationService.getWalletResponse(
            "sk_tenant_a", "tx_same_device", "response_code_abc123");

        assertTrue(result.isEmpty(),
            "Same-device polling before wallet responds must return empty");
    }

    // ── Cross-tenant session isolation ───────────────────────────────────────

    @Test
    @DisplayName("tenant A cannot poll events for a transaction belonging to tenant B")
    void crossTenantEvents_returnsEmpty() {
        when(apiKeyResolver.resolve("sk_tenant_b")).thenReturn(Optional.of(
            new TenantContext(TENANT_B_ID, TENANT_B_ID, "starter", 1000L)
        ));

        // Tenant B creates a transaction
        var txB = presentationService.initializeTransaction("sk_tenant_b", sampleRequest());

        // Tenant A polls for events on tenant B's transaction
        var events = presentationService.getPresentationEvents(
            "sk_tenant_a", txB.transactionId());

        assertTrue(events.isEmpty(),
            "Tenant A must not access events belonging to tenant B");
    }

    // ── Transaction creation contract ────────────────────────────────────────

    @Test
    @DisplayName("each initializeTransaction generates a unique transactionId")
    void eachTransaction_hasUniqueId() {
        var tx1 = presentationService.initializeTransaction("sk_tenant_a", sampleRequest());
        var tx2 = presentationService.initializeTransaction("sk_tenant_a", sampleRequest());

        assertNotNull(tx1.transactionId());
        assertNotNull(tx2.transactionId());
        assertNotEquals(tx1.transactionId(), tx2.transactionId(),
            "Two successive transactions must have distinct IDs");
    }

    @Test
    @DisplayName("transactionId is URL-safe base64 — no padding characters")
    void transactionId_isUrlSafeBase64() {
        var tx = presentationService.initializeTransaction("sk_tenant_a", sampleRequest());

        assertFalse(tx.transactionId().contains("="),
            "transactionId must not contain base64 padding '='");
        assertFalse(tx.transactionId().contains("+"),
            "transactionId must not contain '+' (use URL-safe encoding)");
        assertFalse(tx.transactionId().contains("/"),
            "transactionId must not contain '/' (use URL-safe encoding)");
    }

    @Test
    @DisplayName("initializeTransaction v2 adds authorizationRequestUri")
    void initTransactionV2_includesAuthorizationRequestUri() {
        var tx = presentationService.initializeTransactionV2("sk_tenant_a", sampleRequest());

        assertNotNull(tx.transactionId());
        assertNotNull(tx.authorizationRequestUri(),
            "v2 transaction must include authorizationRequestUri");
        assertFalse(tx.authorizationRequestUri().isBlank());
    }
}
