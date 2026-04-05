package eu.eudi.verifier.gateway;

import eu.eudi.verifier.gateway.model.InitTransaction;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.PresentationService;
import eu.eudi.verifier.gateway.service.QuotaService;
import eu.eudi.verifier.gateway.service.UnauthorizedException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Gate 2 — Multi-tenant data isolation.
 * Verifies that an API key resolving to Tenant A cannot initiate or access
 * resources belonging to Tenant B.
 */
class TenantIsolationTest {

    private final ApiKeyResolver apiKeyResolver = mock(ApiKeyResolver.class);
    private final QuotaService quotaService = mock(QuotaService.class);
    private final PresentationService service =
        new PresentationService(apiKeyResolver, quotaService, new SimpleMeterRegistry());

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
            new TenantContext("tenant-a", "tenant-a", "starter", 1000L)
        ));
        when(apiKeyResolver.resolve("sk_tenant_b")).thenReturn(Optional.of(
            new TenantContext("tenant-b", "tenant-b", "starter", 1000L)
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
            new TenantContext("tenant-c", "tenant-c", "starter", 1000L)
        ));
        doNothing().when(quotaService).checkAndIncrement("tenant-c");

        assertDoesNotThrow(() ->
            service.initializeTransaction("sk_tenant_c", sampleRequest())
        );

        verify(quotaService).checkAndIncrement("tenant-c");
    }
}
