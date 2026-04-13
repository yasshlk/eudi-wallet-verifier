/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MetricsService} using {@link SimpleMeterRegistry}
 * — no Spring context required.
 */
class MetricsServiceTest {

    private SimpleMeterRegistry registry;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metricsService = new MetricsService(registry);
    }

    @Test
    @DisplayName("recordVerification increments eudi_verifications_total with correct tags")
    void recordVerification_incrementsCounter() {
        metricsService.recordVerification("tenant-1", "pid", "success");
        metricsService.recordVerification("tenant-1", "pid", "success");
        metricsService.recordVerification("tenant-1", "pid", "failure");

        Counter successCounter = registry.find("eudi_verifications_total")
            .tag("tenant_id", "tenant-1")
            .tag("credential_type", "pid")
            .tag("status", "success")
            .counter();

        Counter failureCounter = registry.find("eudi_verifications_total")
            .tag("tenant_id", "tenant-1")
            .tag("credential_type", "pid")
            .tag("status", "failure")
            .counter();

        assertThat(successCounter).isNotNull();
        assertThat(successCounter.count()).isEqualTo(2.0);
        assertThat(failureCounter).isNotNull();
        assertThat(failureCounter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("recordVerification handles null tenantId and credentialType gracefully")
    void recordVerification_nullTags_usesUnknown() {
        metricsService.recordVerification(null, null, "success");

        Counter counter = registry.find("eudi_verifications_total")
            .tag("tenant_id", "unknown")
            .tag("credential_type", "unknown")
            .tag("status", "success")
            .counter();

        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("recordQuotaExceeded increments eudi_quota_exceeded_total")
    void recordQuotaExceeded_incrementsCounter() {
        metricsService.recordQuotaExceeded("tenant-2");
        metricsService.recordQuotaExceeded("tenant-2");

        Counter counter = registry.find("eudi_quota_exceeded_total")
            .tag("tenant_id", "tenant-2")
            .counter();

        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(2.0);
    }

    @Test
    @DisplayName("updateTrustListAge sets the eudi_trust_list_age_seconds gauge value")
    void updateTrustListAge_setsGaugeValue() {
        metricsService.updateTrustListAge(3600L);

        Gauge gauge = registry.find("eudi_trust_list_age_seconds").gauge();
        assertThat(gauge).isNotNull();
        assertThat(gauge.value()).isEqualTo(3600.0);

        metricsService.updateTrustListAge(7200L);
        assertThat(gauge.value()).isEqualTo(7200.0);
    }

    @Test
    @DisplayName("updateTrustListAge resets to 0 after successful refresh")
    void updateTrustListAge_resetToZero() {
        metricsService.updateTrustListAge(1800L);
        metricsService.updateTrustListAge(0L);

        Gauge gauge = registry.find("eudi_trust_list_age_seconds").gauge();
        assertThat(gauge).isNotNull();
        assertThat(gauge.value()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("recordWebhookDelivery increments eudi_webhook_delivery_total with status tag")
    void recordWebhookDelivery_incrementsCounter() {
        metricsService.recordWebhookDelivery("delivered");
        metricsService.recordWebhookDelivery("delivered");
        metricsService.recordWebhookDelivery("failed");
        metricsService.recordWebhookDelivery("ssrf_blocked");

        Counter deliveredCounter = registry.find("eudi_webhook_delivery_total")
            .tag("status", "delivered")
            .counter();
        Counter failedCounter = registry.find("eudi_webhook_delivery_total")
            .tag("status", "failed")
            .counter();
        Counter ssrfCounter = registry.find("eudi_webhook_delivery_total")
            .tag("status", "ssrf_blocked")
            .counter();

        assertThat(deliveredCounter).isNotNull();
        assertThat(deliveredCounter.count()).isEqualTo(2.0);
        assertThat(failedCounter).isNotNull();
        assertThat(failedCounter.count()).isEqualTo(1.0);
        assertThat(ssrfCounter).isNotNull();
        assertThat(ssrfCounter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("recordWebhookRetry increments eudi_webhook_retry_total with attempt tag")
    void recordWebhookRetry_incrementsCounter() {
        metricsService.recordWebhookRetry(2);
        metricsService.recordWebhookRetry(3);
        metricsService.recordWebhookRetry(2);

        Counter attempt2Counter = registry.find("eudi_webhook_retry_total")
            .tag("attempt", "2")
            .counter();
        Counter attempt3Counter = registry.find("eudi_webhook_retry_total")
            .tag("attempt", "3")
            .counter();

        assertThat(attempt2Counter).isNotNull();
        assertThat(attempt2Counter.count()).isEqualTo(2.0);
        assertThat(attempt3Counter).isNotNull();
        assertThat(attempt3Counter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("recordSandboxSimulate increments eudi_sandbox_simulate_total with scenario tag")
    void recordSandboxSimulate_incrementsCounter() {
        metricsService.recordSandboxSimulate("success");
        metricsService.recordSandboxSimulate("tampered");
        metricsService.recordSandboxSimulate("success");
        metricsService.recordSandboxSimulate("expired");
        metricsService.recordSandboxSimulate("timeout");

        Counter successCounter = registry.find("eudi_sandbox_simulate_total")
            .tag("scenario", "success")
            .counter();
        Counter tamperedCounter = registry.find("eudi_sandbox_simulate_total")
            .tag("scenario", "tampered")
            .counter();

        assertThat(successCounter).isNotNull();
        assertThat(successCounter.count()).isEqualTo(2.0);
        assertThat(tamperedCounter).isNotNull();
        assertThat(tamperedCounter.count()).isEqualTo(1.0);
    }
}
