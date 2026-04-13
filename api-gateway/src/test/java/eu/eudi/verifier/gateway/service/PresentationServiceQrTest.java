package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.config.VerifierProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests for PresentationService QR and state generation helpers.
 * No Spring context — helpers are package-private for direct invocation.
 */
class PresentationServiceQrTest {

    private PresentationService service;

    @BeforeEach
    void setUp() {
        var props = mock(VerifierProperties.class);
        when(props.auditKey()).thenReturn("test-audit-key-for-unit-tests");
        when(props.baseUrl()).thenReturn("https://example.com");
        when(props.clientId()).thenReturn("test-client");

        service = new PresentationService(
            /* apiKeyResolver */     mock(eu.eudi.verifier.gateway.security.ApiKeyResolver.class),
            /* quotaService */       mock(QuotaService.class),
            /* meterRegistry */      mock(io.micrometer.core.instrument.MeterRegistry.class),
            /* metricsService */     new MetricsService(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()),
            /* properties */         props,
            /* signingKeyProvider */ mock(eu.eudi.verifier.gateway.config.SigningKeyProvider.class),
            /* jdbc */               mock(org.springframework.jdbc.core.JdbcTemplate.class),
            /* objectMapper */       mock(com.fasterxml.jackson.databind.ObjectMapper.class),
            /* vpTokenDispatcher */  mock(eu.eudi.verifier.core.protocol.VpTokenDispatcher.class),
            /* stripeService */      mock(StripeService.class));
    }

    // ── generateState tests ────────────────────────────────────────────────────

    @Test
    @DisplayName("generateState returns same value for same nonce and tenantId")
    void generateState_deterministic() {
        String nonce = "test-nonce-value";
        String tenantId = "00000000-0000-0000-0000-000000000001";

        String state1 = service.generateState(nonce, tenantId);
        String state2 = service.generateState(nonce, tenantId);

        assertThat(state1).isEqualTo(state2);
    }

    @Test
    @DisplayName("generateState returns different value for different tenantId")
    void generateState_differentTenantProducesDifferentState() {
        String nonce = "shared-nonce-value";
        String tenantA = "00000000-0000-0000-0000-000000000001";
        String tenantB = "00000000-0000-0000-0000-000000000002";

        String stateA = service.generateState(nonce, tenantA);
        String stateB = service.generateState(nonce, tenantB);

        assertThat(stateA).isNotEqualTo(stateB);
    }

    @Test
    @DisplayName("generateState produces base64url-encoded output (no +, /, or =)")
    void generateState_isBase64UrlEncoded() {
        String state = service.generateState("any-nonce", "any-tenant");

        assertThat(state)
            .doesNotContain("+")
            .doesNotContain("/")
            .doesNotContain("=");
    }

    @Test
    @DisplayName("generateState returns different value for different nonce")
    void generateState_differentNonceProducesDifferentState() {
        String tenantId = "00000000-0000-0000-0000-000000000001";

        String state1 = service.generateState("nonce-alpha", tenantId);
        String state2 = service.generateState("nonce-beta", tenantId);

        assertThat(state1).isNotEqualTo(state2);
    }

    // ── generateQrCode tests ───────────────────────────────────────────────────

    @Test
    @DisplayName("generateQrCode returns non-empty base64 string for valid content")
    void generateQrCode_validContent_returnsBase64() {
        String qr = service.generateQrCode("openid4vp://?request_uri=https://example.com/verify/request/abc");

        assertThat(qr)
            .isNotEmpty()
            .matches("[A-Za-z0-9+/=]+");
    }

    @Test
    @DisplayName("generateQrCode returns empty string for empty input (defensive)")
    void generateQrCode_emptyContent_returnsEmpty() {
        String qr = service.generateQrCode("");

        assertThat(qr).isEmpty();
    }
}
