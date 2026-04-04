package eu.eudi.verifier.gateway;

import eu.eudi.verifier.gateway.webhook.WebhookUrlValidator;
import eu.eudi.verifier.gateway.webhook.WebhookUrlValidator.SsrfBlockedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Gate 3 — SSRF blocklist for webhook URLs.
 * Verifies that RFC1918, loopback, link-local, and non-HTTPS URLs are rejected.
 */
class WebhookSsrfBlocklistTest {

    private final WebhookUrlValidator validator = new WebhookUrlValidator();

    @Test
    void rejectsBlankUrl() {
        assertThrows(SsrfBlockedException.class, () -> validator.validate(""));
        assertThrows(SsrfBlockedException.class, () -> validator.validate(null));
    }

    @Test
    void rejectsHttpScheme() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("http://example.com/hook"));
    }

    @Test
    void rejectsFtpScheme() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("ftp://example.com/hook"));
    }

    @Test
    void rejectsLocalhostByName() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://localhost/hook"));
    }

    @Test
    void rejectsLoopback127_0_0_1() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://127.0.0.1/hook"));
    }

    @Test
    void rejectsLoopback127_1_2_3() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://127.1.2.3/hook"));
    }

    @Test
    void rejectsRfc1918_10Range() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://10.0.0.1/hook"));
    }

    @Test
    void rejectsRfc1918_192_168Range() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://192.168.1.1/hook"));
    }

    @Test
    void rejectsRfc1918_172_16Range() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://172.16.0.1/hook"));
    }

    @Test
    void rejectsRfc1918_172_31Range() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://172.31.255.255/hook"));
    }

    @Test
    void rejectsLinkLocal_169_254() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://169.254.169.254/hook"));
    }

    @ParameterizedTest(name = "blocks: {0}")
    @ValueSource(strings = {
        "http://example.com/webhook",
        "https://localhost/webhook",
        "https://127.0.0.1/webhook",
        "https://10.0.0.1/webhook",
        "https://192.168.1.100/webhook",
        "https://172.16.1.1/webhook",
        "https://169.254.169.254/webhook"
    })
    void parameterized_rejectsBlockedUrls(String url) {
        assertThrows(SsrfBlockedException.class, () -> validator.validate(url),
            "Expected SSRF block for: " + url);
    }
}
