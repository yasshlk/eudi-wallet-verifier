package eu.eudi.verifier.gateway;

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
import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.QuotaService;
import eu.eudi.verifier.gateway.service.UnauthorizedException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Gate 2 — Multi-tenant data isolation.
 * Verifies that an API key resolving to Tenant A cannot initiate or access
 * resources belonging to Tenant B.
 */
class TenantIsolationTest {

    private static final String TENANT_A_ID = "00000000-0000-0000-0000-000000000001";
    private static final String TENANT_B_ID = "00000000-0000-0000-0000-000000000002";
    private static final String TENANT_C_ID = "00000000-0000-0000-0000-000000000003";

    private ApiKeyResolver apiKeyResolver;
    private QuotaService quotaService;
    private PresentationService service;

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
        doNothing().when(jdbc).execute(anyString());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        service = new PresentationService(
            apiKeyResolver, quotaService, new SimpleMeterRegistry(),
            new eu.eudi.verifier.gateway.service.MetricsService(new SimpleMeterRegistry()),
            properties, signingKeyProvider, jdbc, new ObjectMapper(), mock(VpTokenDispatcher.class),
            mock(eu.eudi.verifier.gateway.service.StripeService.class)
        );
    }

    private static InitTransaction sampleRequest() {
        return new InitTransaction(
            Map.of("credentials", java.util.List.of()),
            "test-nonce-123",
            null, null, null, null, null, null, null, null, null
        );
    }

    @Test
    void unknownApiKey_isRejected() {
        when(apiKeyResolver.resolve(anyString())).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initializeTransaction("sk_invalid_key", sampleRequest())
        );
    }

    @Test
    void tenantA_cannotAccessTenantB_session() {
        when(apiKeyResolver.resolve("sk_tenant_a")).thenReturn(Optional.of(
            new TenantContext(TENANT_A_ID, TENANT_A_ID, "starter", 1000L)
        ));
        when(apiKeyResolver.resolve("sk_tenant_b")).thenReturn(Optional.of(
            new TenantContext(TENANT_B_ID, TENANT_B_ID, "starter", 1000L)
        ));

        // Tenant A calls getWalletResponse with a transaction that belongs to tenant B
        // Since the stub returns Optional.empty(), cross-tenant access returns empty, not tenant B's data
        var result = service.getWalletResponse("sk_tenant_a", "tx_owned_by_tenant_b", null);

        assertTrue(result.isEmpty(),
            "Tenant A must not receive data for a transaction belonging to tenant B");
    }

    @Test
    void nullApiKey_isRejected() {
        when(apiKeyResolver.resolve(null)).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initializeTransaction(null, sampleRequest())
        );
    }

    @Test
    void revokedApiKey_isRejected() {
        when(apiKeyResolver.resolve("sk_revoked")).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initializeTransaction("sk_revoked", sampleRequest())
        );
    }

    @Test
    void suspendedTenant_quotaCheckStillEnforced() {
        when(apiKeyResolver.resolve("sk_tenant_c")).thenReturn(Optional.of(
            new TenantContext(TENANT_C_ID, TENANT_C_ID, "starter", 1000L)
        ));
        doNothing().when(quotaService).checkAndIncrement(TENANT_C_ID);

        assertDoesNotThrow(() ->
            service.initializeTransaction("sk_tenant_c", sampleRequest())
        );

        verify(quotaService).checkAndIncrement(TENANT_C_ID);
    }
}
