package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.config.VerifierProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("StripeService — pricing and event reporting")
class StripeServiceTest {

    private StripeService stripeService;

    @BeforeEach
    void setUp() {
        var properties = mock(VerifierProperties.class);
        var stripe = mock(VerifierProperties.Stripe.class);
        when(properties.stripe()).thenReturn(stripe);
        when(stripe.secretKey()).thenReturn(""); // disabled — no real Stripe calls

        stripeService = new StripeService(
            properties, mock(JdbcTemplate.class), new SimpleMeterRegistry());
    }

    @Test
    @DisplayName("starter within quota — no overage")
    void starter_withinQuota_noOverage() {
        var b = stripeService.calculateCostBreakdown("starter", 500);
        assertEquals(14900, b.baseFeeCents());
        assertEquals(0, b.overageCalls());
        assertEquals(0, b.overageCostCents());
        assertEquals(14900, b.totalCostCents());
    }

    @Test
    @DisplayName("starter over quota — correct overage calculation")
    void starter_overQuota_correctOverage() {
        var b = stripeService.calculateCostBreakdown("starter", 1124);
        assertEquals(1000, b.includedCalls());
        assertEquals(124, b.overageCalls());
        assertEquals(124 * 20, b.overageCostCents()); // 20 cents/call
        assertEquals(14900 + 124 * 20, b.totalCostCents());
    }

    @Test
    @DisplayName("growth exactly at quota boundary — zero overage")
    void growth_atBoundary_zeroOverage() {
        var b = stripeService.calculateCostBreakdown("growth", 10000);
        assertEquals(10000, b.includedCalls());
        assertEquals(0, b.overageCalls());
        assertEquals(49900, b.totalCostCents());
    }

    @Test
    @DisplayName("scale plan — overage at 5 cents/call")
    void scale_overage_fiveCentsPerCall() {
        var b = stripeService.calculateCostBreakdown("scale", 100200);
        assertEquals(200, b.overageCalls());
        assertEquals(200 * 5, b.overageCostCents());
    }

    @Test
    @DisplayName("percentUsed is capped at 100 when over limit")
    void percentUsed_cappedAt100() {
        var b = stripeService.calculateCostBreakdown("starter", 5000);
        assertEquals(100.0, b.percentUsed(), 0.001);
    }

    @Test
    @DisplayName("reportVerificationEvent when Stripe disabled — does not throw")
    void reportVerificationEvent_stripeDisabled_doesNotThrow() {
        assertDoesNotThrow(() ->
            stripeService.reportVerificationEvent("cus_test", "tenant-1"));
    }

    @Test
    @DisplayName("reportVerificationEvent with null customerId — does not throw")
    void reportVerificationEvent_nullCustomer_doesNotThrow() {
        assertDoesNotThrow(() ->
            stripeService.reportVerificationEvent(null, "tenant-1"));
    }

    @Test
    @DisplayName("unknown plan falls back to starter pricing")
    void unknownPlan_fallsBackToStarter() {
        var b = stripeService.calculateCostBreakdown("enterprise", 500);
        assertEquals(14900, b.baseFeeCents());
    }
}
