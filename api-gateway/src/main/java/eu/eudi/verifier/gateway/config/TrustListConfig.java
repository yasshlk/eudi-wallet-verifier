package eu.eudi.verifier.gateway.config;

import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.MalformedURLException;
import java.net.URL;

/**
 * Manages periodic refresh of the EU Trusted List into the {@link TrustedIssuerRegistry}.
 *
 * <p>Refresh schedule:
 * <ul>
 *   <li>Eager load on {@link ApplicationReadyEvent} (once at startup)</li>
 *   <li>Scheduled every 6 hours</li>
 * </ul>
 *
 * <p>Failures are caught and logged as WARN — they must never crash startup or
 * interrupt the refresh cycle. The cache keeps stale data on failure (fail-open).
 */
@Configuration
public class TrustListConfig {

    private static final Logger log = LoggerFactory.getLogger(TrustListConfig.class);

    private final TrustedIssuerRegistry trustedIssuerRegistry;
    private final VerifierProperties properties;

    public TrustListConfig(
            TrustedIssuerRegistry trustedIssuerRegistry,
            VerifierProperties properties) {
        this.trustedIssuerRegistry = trustedIssuerRegistry;
        this.properties = properties;
    }

    /**
     * Eager load at application startup. Failure is non-fatal — startup continues.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        log.info("Trust List: eager load on startup from {}", properties.trustListUrl());
        refresh();
    }

    /**
     * Scheduled refresh every 6 hours (fixed rate).
     */
    @Scheduled(fixedRateString = "${eudi.verifier.trust-list-refresh-rate-ms:21600000}")
    public void scheduledRefresh() {
        log.debug("Trust List: scheduled refresh from {}", properties.trustListUrl());
        refresh();
    }

    private void refresh() {
        String urlStr = properties.trustListUrl();
        if (urlStr == null || urlStr.isBlank()) {
            log.warn("Trust List URL is not configured — skipping refresh");
            return;
        }
        try {
            URL url = new URL(urlStr);
            int count = trustedIssuerRegistry.loadFrom(url);
            log.info("Trust List refreshed: {} trusted issuers loaded from {}", count, urlStr);
        } catch (MalformedURLException e) {
            log.warn("Trust List URL is malformed: '{}' — skipping refresh: {}", urlStr, e.getMessage());
        } catch (Exception e) {
            log.warn("Trust List refresh failed for '{}' — keeping stale cache: {}", urlStr, e.getMessage());
        }
    }
}
