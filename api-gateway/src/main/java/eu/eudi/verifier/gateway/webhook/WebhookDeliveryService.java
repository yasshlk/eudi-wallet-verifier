package eu.eudi.verifier.gateway.webhook;

import eu.eudi.verifier.gateway.service.MetricsService;
import eu.eudi.verifier.gateway.webhook.WebhookUrlValidator.SsrfBlockedException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Delivers webhook events with HMAC-SHA256 signing and exponential backoff retry.
 *
 * <p>DNS-rebinding defence: {@link WebhookUrlValidator#validate(String)} is called
 * <strong>before every HTTP attempt</strong>, including retries. If the URL resolves
 * to a blocked IP at delivery time (post-rebind), the attempt is abandoned immediately
 * with status {@code SSRF_BLOCKED} and no further retries are made.
 *
 * <p>Retry schedule:
 * <ol>
 *   <li>Immediate</li>
 *   <li>30 seconds</li>
 *   <li>5 minutes</li>
 *   <li>30 minutes</li>
 *   <li>2 hours → FAILED, admin notified</li>
 * </ol>
 *
 * <p>Signature header: {@code X-EUDI-Signature: t={timestamp},v1={hmac_hex}}
 * where v1 = HMAC-SHA256(secret, timestamp + "." + body).
 * Replay protection: reject if |now - t| > 300 seconds.
 */
@Service
public class WebhookDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryService.class);
    private static final long[] RETRY_DELAYS_SECONDS = {0, 30, 300, 1800, 7200};
    private static final int MAX_RETRIES = 5;

    private final RestClient restClient;
    private final MeterRegistry meterRegistry;
    private final MetricsService metricsService;
    private final WebhookUrlValidator webhookUrlValidator;

    public WebhookDeliveryService(
            MeterRegistry meterRegistry,
            MetricsService metricsService,
            WebhookUrlValidator webhookUrlValidator) {
        this.restClient = RestClient.create();
        this.meterRegistry = meterRegistry;
        this.metricsService = metricsService;
        this.webhookUrlValidator = webhookUrlValidator;
    }

    @Async
    public void deliver(
            String endpointUrl, String payload,
            String webhookSecret, String tenantId) {

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (attempt > 1) {
                    long delaySecs = RETRY_DELAYS_SECONDS[attempt - 1];
                    log.info("Webhook retry {}/{} for tenant={} delay={}s",
                        attempt, MAX_RETRIES, tenantId, delaySecs);
                    metricsService.recordWebhookRetry(attempt);
                    Thread.sleep(delaySecs * 1000L);
                }

                // Re-validate before every HTTP call — DNS rebinding defence
                webhookUrlValidator.validate(endpointUrl);

                long timestamp = Instant.now().getEpochSecond();
                String signature = computeSignature(webhookSecret, timestamp, payload);
                String signatureHeader = "t=" + timestamp + ",v1=" + signature;

                restClient.post()
                    .uri(endpointUrl)
                    .header("Content-Type", "application/json")
                    .header("X-EUDI-Signature", signatureHeader)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

                log.info("Webhook delivered: tenant={} attempt={} url={}",
                    tenantId, attempt, endpointUrl);
                meterRegistry.counter("eudi.webhooks.delivered", "tenant", tenantId).increment();
                metricsService.recordWebhookDelivery("delivered");
                return;

            } catch (SsrfBlockedException e) {
                // DNS rebinding detected at delivery time — abort all retries immediately
                log.error(
                    "SSRF_BLOCKED: webhook delivery aborted at attempt {}/{} for tenant={} url={}: {}",
                    attempt, MAX_RETRIES, tenantId, endpointUrl, e.getMessage());
                meterRegistry.counter("eudi.webhooks.ssrf_blocked", "tenant", tenantId).increment();
                metricsService.recordWebhookDelivery("ssrf_blocked");
                return;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Webhook delivery interrupted for tenant={}", tenantId);
                return;

            } catch (Exception e) {
                log.warn("Webhook delivery attempt {}/{} failed for tenant={}: {}",
                    attempt, MAX_RETRIES, tenantId, e.getMessage());
                meterRegistry.counter("eudi.webhooks.failed", "tenant", tenantId).increment();
                metricsService.recordWebhookDelivery("failed");
            }
        }

        log.error("Webhook PERMANENTLY FAILED after {} attempts for tenant={} url={}",
            MAX_RETRIES, tenantId, endpointUrl);
        meterRegistry.counter("eudi.webhooks.permanent_failure", "tenant", tenantId).increment();
        // TODO: notify admin via PagerDuty
    }

    String computeSignature(String secret, long timestamp, String payload) {
        try {
            String signingInput = timestamp + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hmac = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 signing failed", e);
        }
    }
}
