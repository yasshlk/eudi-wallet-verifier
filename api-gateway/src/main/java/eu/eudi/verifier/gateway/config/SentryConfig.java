package eu.eudi.verifier.gateway.config;

import io.sentry.EventProcessor;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * Sentry configuration — RGPD-safe.
 *
 * <p>Scrubs sensitive HTTP headers and known PII-carrying extras before any event
 * is transmitted. {@code send-default-pii} is set to {@code false} in application.yml;
 * this bean adds a second defensive layer via {@link EventProcessor}.
 *
 * <p>When {@code SENTRY_DSN} is empty or unset the Sentry SDK is a complete no-op
 * (SDK default behaviour — no network calls, no overhead).
 */
@Configuration
public class SentryConfig {

    private static final Set<String> SCRUB_HEADERS = Set.of(
            "authorization", "cookie", "x-api-key"
    );

    private static final Set<String> SCRUB_EXTRAS = Set.of(
            "api_key", "vp_token", "password", "jwt", "secret", "token"
    );

    @Bean
    public SentryOptions.BeforeSendCallback sentryBeforeSend() {
        return (event, hint) -> {
            scrubRequest(event);
            scrubExtras(event);
            return event;
        };
    }

    private void scrubRequest(SentryEvent event) {
        if (event.getRequest() == null || event.getRequest().getHeaders() == null) {
            return;
        }
        SCRUB_HEADERS.forEach(h -> event.getRequest().getHeaders().remove(h));
    }

    private void scrubExtras(SentryEvent event) {
        var extras = event.getExtras();
        if (extras == null) {
            return;
        }
        SCRUB_EXTRAS.forEach(extras::remove);
    }
}
