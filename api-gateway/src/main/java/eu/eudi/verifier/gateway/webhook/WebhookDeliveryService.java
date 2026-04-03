package eu.eudi.verifier.gateway.webhook;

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
 * Retry schedule:
 * 1. Immediate
 * 2. 30 seconds
 * 3. 5 minutes
 * 4. 30 minutes
 * 5. 2 hours -> FAILED, admin notified
 *
 * Signature header: X-EUDI-Signature: t={timestamp},v1={hmac_hex}
 * v1 = HMAC-SHA256(secret, timestamp + "." + body)
 * Replay protection: reject if |now - t| > 300 seconds
 */
@Service
public class WebhookDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryService.class);
    private static final long[] RETRY_DELAYS_SECONDS = {0, 30, 300, 1800, 7200};
    private static final int MAX_RETRIES = 5;

    private final RestClient restClient;
    private final MeterRegistry meterRegistry;

    public WebhookDeliveryService(MeterRegistry meterRegistry) {
        this.restClient = RestClient.create();
        this.meterRegistry = meterRegistry;
    }

    @Async
    public void deliver(String endpointUrl, String payload, String webhookSecret, String tenantId) {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (attempt > 1) {
                    long delaySecs = RETRY_DELAYS_SECONDS[attempt - 1];
                    log.info("Webhook retry {}/{} for tenant={} delay={}s", attempt, MAX_RETRIES, tenantId, delaySecs);
                    Thread.sleep(delaySecs * 1000);
                }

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

                log.info("Webhook delivered: tenant={} attempt={} url={}", tenantId, attempt, endpointUrl);
                meterRegistry.counter("eudi.webhooks.delivered", "tenant", tenantId).increment();
                return;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Webhook delivery interrupted for tenant={}", tenantId);
                return;
            } catch (Exception e) {
                log.warn("Webhook delivery attempt {}/{} failed for tenant={}: {}", attempt, MAX_RETRIES, tenantId, e.getMessage());
                meterRegistry.counter("eudi.webhooks.failed", "tenant", tenantId).increment();
            }
        }

        log.error("Webhook PERMANENTLY FAILED after {} attempts for tenant={} url={}", MAX_RETRIES, tenantId, endpointUrl);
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
