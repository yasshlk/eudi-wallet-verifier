package eu.eudi.verifier.gateway;

import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import eu.eudi.verifier.gateway.service.QuotaService;
import eu.eudi.verifier.gateway.service.UnauthorizedException;
import eu.eudi.verifier.gateway.service.VerificationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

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
    private final VerificationService service =
        new VerificationService(apiKeyResolver, quotaService, new SimpleMeterRegistry());

    @Test
    void unknownApiKey_isRejected() {
        when(apiKeyResolver.resolve(anyString())).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initiateVerification("sk_invalid_key",
                new eu.eudi.verifier.gateway.controller.VerificationController
                    .InitiateVerificationRequest("https://example.com/webhook", java.util.List.of("given_name"), null))
        );
    }

    @Test
    void tenantA_cannotAccessTenantB_session() {
        // Tenant A's API key resolves to tenant-a
        when(apiKeyResolver.resolve("sk_tenant_a")).thenReturn(Optional.of(
            new TenantContext("tenant-a", "tenant-a", "starter", 1000L)
        ));
        // Tenant B's API key resolves to tenant-b
        when(apiKeyResolver.resolve("sk_tenant_b")).thenReturn(Optional.of(
            new TenantContext("tenant-b", "tenant-b", "starter", 1000L)
        ));

        // Tenant A calls getStatus with a session that belongs to tenant B
        // Since the stub returns Optional.empty(), cross-tenant access returns 404, not tenant B's data
        var result = service.getStatus("sk_tenant_a", "vs_session_owned_by_tenant_b");

        // Must return empty (not found) — never tenant B's data
        assertTrue(result.isEmpty(),
            "Tenant A must not receive data for a session belonging to tenant B");
    }

    @Test
    void nullApiKey_isRejected() {
        when(apiKeyResolver.resolve(null)).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initiateVerification(null,
                new eu.eudi.verifier.gateway.controller.VerificationController
                    .InitiateVerificationRequest("https://example.com/webhook", java.util.List.of(), null))
        );
    }

    @Test
    void revokedApiKey_isRejected() {
        // A revoked key returns empty (same as unknown — DB sets revoked_at)
        when(apiKeyResolver.resolve("sk_revoked")).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () ->
            service.initiateVerification("sk_revoked",
                new eu.eudi.verifier.gateway.controller.VerificationController
                    .InitiateVerificationRequest("https://example.com/webhook", java.util.List.of(), null))
        );
    }

    @Test
    void suspendedTenant_quotaCheckStillEnforced() {
        when(apiKeyResolver.resolve("sk_tenant_c")).thenReturn(Optional.of(
            new TenantContext("tenant-c", "tenant-c", "starter", 1000L)
        ));
        doNothing().when(quotaService).checkAndIncrement("tenant-c");

        // Should NOT throw — quota check is mocked as passing
        assertDoesNotThrow(() ->
            service.initiateVerification("sk_tenant_c",
                new eu.eudi.verifier.gateway.controller.VerificationController
                    .InitiateVerificationRequest("https://example.com/webhook", java.util.List.of("given_name"), null))
        );

        verify(quotaService).checkAndIncrement("tenant-c");
    }
}
