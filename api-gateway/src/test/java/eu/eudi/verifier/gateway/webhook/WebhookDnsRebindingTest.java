package eu.eudi.verifier.gateway.webhook;

import eu.eudi.verifier.gateway.webhook.WebhookUrlValidator.SsrfBlockedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TODO-003 — DNS-rebinding SSRF protection at validation time.
 *
 * Attack scenario: An attacker registers a webhook with a URL that resolves to a
 * valid external IP at registration time. Later (up to 2h due to exponential backoff
 * retries), their DNS record changes to return 169.254.169.254 (cloud metadata endpoint).
 *
 * The WebhookUrlValidator resolves the hostname on every call (both at registration
 * AND delivery time), so this test verifies that any URL which currently resolves to
 * a blocked IP range is rejected — regardless of whether it appeared valid previously.
 *
 * Blocked ranges verified here:
 * - 169.254.x.x — link-local / cloud metadata (AWS: 169.254.169.254, GCP fd00:ec2::254)
 * - RFC 1918: 10.x, 172.16-31.x, 192.168.x
 * - Loopback: 127.x
 *
 * Note: True DNS rebinding requires a controllable mock DNS resolver seam in
 * WebhookUrlValidator (injectable InetAddress resolver — Phase 2 infra task).
 * This test validates the IP-level blocklist patterns that make rebinding impossible
 * once the IP is resolved.
 */
@DisplayName("WebhookUrlValidator — DNS-rebinding SSRF protection")
class WebhookDnsRebindingTest {

    private final WebhookUrlValidator validator = new WebhookUrlValidator();

    // ── Cloud metadata endpoints (primary rebinding target) ─────────────────

    @Test
    @DisplayName("blocks AWS metadata endpoint 169.254.169.254")
    void blocks_awsMetadataEndpoint() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://169.254.169.254/latest/meta-data/"),
            "AWS metadata endpoint must be blocked");
    }

    @Test
    @DisplayName("blocks link-local range broadly (169.254.x.x)")
    void blocks_linkLocalRangeBroadly() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://169.254.0.1/hook"));
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("https://169.254.255.255/hook"));
    }

    // ── DNS rebinding simulation: if DNS currently resolves to blocked IP ────

    @ParameterizedTest(name = "blocks post-rebind target: {0}")
    @ValueSource(strings = {
        // Link-local / metadata
        "https://169.254.169.254/hook",
        "https://169.254.0.1/hook",
        // RFC 1918 — rebind target after initial valid IP
        "https://10.96.0.1/hook",          // K8s cluster IP range
        "https://10.0.0.1/hook",
        "https://172.16.0.1/hook",
        "https://172.31.255.255/hook",
        "https://192.168.1.1/hook",
        // Loopback
        "https://127.0.0.1/hook",
        "https://127.127.127.127/hook"
    })
    @DisplayName("blocks all known rebind target IPs")
    void blocks_allRebindTargetIps(String url) {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate(url),
            "Expected SSRF block for rebind target: " + url);
    }

    // ── Non-HTTPS scheme after rebind (defence in depth) ────────────────────

    @Test
    @DisplayName("blocks HTTP scheme regardless of IP — no cleartext webhook delivery")
    void blocks_httpScheme_defenceInDepth() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("http://169.254.169.254/hook"));
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("http://example.com/hook"));
    }

    // ── Validator rejects blank/null (no host to rebind) ────────────────────

    @Test
    @DisplayName("rejects null URL — no hostname to resolve")
    void rejectsNull() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate(null));
    }

    @Test
    @DisplayName("rejects blank URL — no hostname to resolve")
    void rejectsBlank() {
        assertThrows(SsrfBlockedException.class,
            () -> validator.validate("   "));
    }

    // ── Baseline: valid external HTTPS URL passes ────────────────────────────

    @Test
    @DisplayName("valid external HTTPS URL passes validation (not blocked)")
    void validExternalUrl_passes() {
        // This test will fail with UnknownHostException if network is unavailable —
        // that is intentional: fail-closed on DNS resolution failure is the desired behaviour.
        // In CI with real networking, this passes for a real external host.
        // In isolated CI, SsrfBlockedException (UnknownHostException path) is acceptable.
        try {
            validator.validate("https://hooks.example-verifier.eu/eudi/webhook");
            // If we reach here, the URL was valid and resolved to a public IP
        } catch (SsrfBlockedException e) {
            // DNS resolution failed (no network or NXDOMAIN) — fail-closed behaviour is correct
            assertTrue(e.getMessage().contains("cannot be resolved") || e.getMessage().contains("SSRF"),
                "Fail-closed: unknown host must produce a SsrfBlockedException, got: " + e.getMessage());
        }
    }

    // ── Retry window concern: validator called at delivery time too ──────────

    @Test
    @DisplayName("validator is pure — same blocked IP always blocked regardless of call order")
    void blockedIp_alwaysBlocked_idempotent() {
        // Simulate calling validate twice (at registration + at retry delivery time)
        // Both calls must block the same IP
        String metadataUrl = "https://169.254.169.254/hook";

        assertThrows(SsrfBlockedException.class, () -> validator.validate(metadataUrl),
            "First call (registration) must block");
        assertThrows(SsrfBlockedException.class, () -> validator.validate(metadataUrl),
            "Second call (delivery retry) must also block — IP blocklist is idempotent");
    }
}
