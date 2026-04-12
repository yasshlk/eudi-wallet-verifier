package eu.eudi.verifier.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Bound from the {@code eudi.verifier} configuration namespace.
 *
 * <p>All fields support environment-variable overrides via Spring's relaxed binding.
 * The signing key file is loaded lazily — if the file does not exist at startup a
 * warning is logged and an ephemeral EC key is generated for development purposes.
 */
@ConfigurationProperties(prefix = "eudi.verifier")
public record VerifierProperties(
    String clientId,
    String signingKeyPath,
    String baseUrl,
    String auditKey,
    String trustListUrl,
    Stripe stripe,
    Webhook webhook,
    Session session,
    RateLimit rateLimit,
    Quota quota
) {

    public record Stripe(
        String secretKey,
        String webhookSecret,
        String meterId,
        Map<String, String> planPriceIds
    ) {}

    public record Webhook(int timeoutSeconds, int maxRetries) {}
    public record Session(int ttlMinutes) {}
    public record RateLimit(int perSecond, int perMinute) {}
    public record Quota(int warningThresholdPercent) {}
}
