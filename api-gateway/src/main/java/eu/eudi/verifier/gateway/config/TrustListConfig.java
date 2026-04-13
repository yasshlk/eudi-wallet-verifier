package eu.eudi.verifier.gateway.config;

import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.gateway.service.TrustListService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Manages periodic refresh of the EU Trusted List into the {@link TrustedIssuerRegistry}.
 *
 * <p>Refresh schedule:
 * <ul>
 *   <li>Eager load on {@link ApplicationReadyEvent} (once at startup)</li>
 *   <li>Scheduled every 6 hours (configurable via
 *       {@code eudi.verifier.trust-list-refresh-rate-ms})</li>
 * </ul>
 *
 * <p>Failures are caught and logged as WARN — they must never crash startup or
 * interrupt the refresh cycle. The cache keeps stale data on failure (fail-open).
 *
 * <p>The actual fetch, XMLDSig verification, DB upsert, and Caffeine cache reload
 * are delegated to {@link TrustListService#fetchAndRefresh()}.
 */
@Configuration
public class TrustListConfig {

    private static final Logger log = LoggerFactory.getLogger(TrustListConfig.class);

    private final TrustListService trustListService;
    private final VerifierProperties properties;

    public TrustListConfig(
            TrustListService trustListService,
            VerifierProperties properties) {
        this.trustListService = trustListService;
        this.properties = properties;
    }

    /**
     * Eager load at application startup. Failure is non-fatal — startup continues.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        log.info("Trust List: eager load on startup (LOTL)");
        refresh();
    }

    /**
     * Scheduled refresh every 6 hours (fixed rate).
     */
    @Scheduled(fixedRateString = "${eudi.verifier.trust-list-refresh-rate-ms:21600000}")
    public void scheduledRefresh() {
        log.debug("Trust List: scheduled refresh (LOTL), configured URL={}",
            properties.trustListUrl());
        // Update age gauge before attempting refresh so staleness is visible even on failure
        trustListService.updateAgeMetric();
        refresh();
    }

    private void refresh() {
        try {
            int count = trustListService.fetchAndRefresh();
            if (count >= 0) {
                log.info("Trust List refreshed: {} entries upserted", count);
            } else {
                log.warn("Trust List refresh skipped: XMLDSig validation failed — keeping stale cache");
            }
        } catch (Exception e) {
            log.warn("Trust List refresh failed — keeping stale cache: {}", e.getMessage());
        }
    }
}
