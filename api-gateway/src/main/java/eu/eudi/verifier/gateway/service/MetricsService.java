/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Central SLO metrics facade for the api-gateway.
 *
 * <p>Emits the following Micrometer counters and gauges at
 * {@code /actuator/prometheus}:
 * <ul>
 *   <li>{@code eudi_verifications_total} — counter, tags: tenant_id, credential_type, status</li>
 *   <li>{@code eudi_quota_exceeded_total} — counter, tag: tenant_id</li>
 *   <li>{@code eudi_trust_list_age_seconds} — gauge: seconds since last successful LOTL refresh</li>
 *   <li>{@code eudi_webhook_delivery_total} — counter, tag: status (delivered/failed/ssrf_blocked)</li>
 *   <li>{@code eudi_webhook_retry_total} — counter, tag: attempt</li>
 *   <li>{@code eudi_sandbox_simulate_total} — counter, tag: scenario</li>
 * </ul>
 */
@Service
public class MetricsService {

    private final MeterRegistry registry;
    private final AtomicLong trustListAgeSeconds = new AtomicLong(0);

    public MetricsService(MeterRegistry registry) {
        this.registry = registry;
        Gauge.builder("eudi_trust_list_age_seconds", trustListAgeSeconds, AtomicLong::get)
             .description("Seconds since last successful EU LOTL trust list refresh")
             .register(registry);
    }

    public void recordVerification(String tenantId, String credentialType, String status) {
        Counter.builder("eudi_verifications_total")
               .tag("tenant_id", tenantId != null ? tenantId : "unknown")
               .tag("credential_type", credentialType != null ? credentialType : "unknown")
               .tag("status", status)
               .description("Total verification requests")
               .register(registry)
               .increment();
    }

    public void recordQuotaExceeded(String tenantId) {
        Counter.builder("eudi_quota_exceeded_total")
               .tag("tenant_id", tenantId != null ? tenantId : "unknown")
               .description("Quota exceeded events per tenant")
               .register(registry)
               .increment();
    }

    public void updateTrustListAge(long ageSeconds) {
        trustListAgeSeconds.set(ageSeconds);
    }

    public void recordWebhookDelivery(String status) {
        Counter.builder("eudi_webhook_delivery_total")
               .tag("status", status)
               .description("Webhook delivery attempts by status (delivered/failed/ssrf_blocked)")
               .register(registry)
               .increment();
    }

    public void recordWebhookRetry(int attempt) {
        Counter.builder("eudi_webhook_retry_total")
               .tag("attempt", String.valueOf(attempt))
               .description("Webhook retry attempts by attempt number")
               .register(registry)
               .increment();
    }

    public void recordSandboxSimulate(String scenario) {
        Counter.builder("eudi_sandbox_simulate_total")
               .tag("scenario", scenario)
               .description("Sandbox simulation calls by scenario")
               .register(registry)
               .increment();
    }
}
