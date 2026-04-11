package eu.eudi.verifier.gateway.webhook;

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates webhook URLs to prevent SSRF attacks, including DNS-rebinding.
 *
 * <p>Blocks:
 * <ul>
 *   <li>RFC 1918 private ranges: 10.x.x.x, 172.16–31.x.x, 192.168.x.x</li>
 *   <li>Loopback: 127.x.x.x, ::1</li>
 *   <li>Link-local: 169.254.x.x (AWS/GCP/Azure metadata endpoint)</li>
 *   <li>IPv6 metadata: fd00:ec2::254 (GCP/AWS IPv6 metadata)</li>
 *   <li>Non-HTTPS schemes</li>
 *   <li>Localhost hostnames</li>
 * </ul>
 *
 * <p>DNS rebinding defence: a {@link DnsResolver} is injected and called on
 * every {@link #validate} invocation. Callers (including retry loops in
 * {@link WebhookDeliveryService}) must call validate before each HTTP request
 * to ensure the current DNS answer is still safe.
 */
@Component
public class WebhookUrlValidator {

    private static final Pattern RFC1918_10    = Pattern.compile("^10\\..+");
    private static final Pattern RFC1918_172   = Pattern.compile("^172\\.(1[6-9]|2[0-9]|3[01])\\..+");
    private static final Pattern RFC1918_192   = Pattern.compile("^192\\.168\\..+");
    private static final Pattern LOOPBACK_127  = Pattern.compile("^127\\..+");
    private static final Pattern LINK_LOCAL    = Pattern.compile("^169\\.254\\..+");

    /** IPv6 addresses that must be blocked regardless of how they are formatted. */
    private static final Set<String> BLOCKED_IPV6_LITERALS = Set.of(
        "::1",                // IPv6 loopback
        "0:0:0:0:0:0:0:1",   // long form of ::1
        "fd00:ec2::254",      // GCP/AWS IPv6 metadata
        "fd00:ec2:0:0:0:0:0:254"  // long form of fd00:ec2::254
    );

    private final DnsResolver dnsResolver;

    /**
     * Production constructor — uses the system DNS resolver.
     */
    public WebhookUrlValidator() {
        this(DnsResolver.SYSTEM);
    }

    /**
     * Injectable constructor for testing DNS-rebinding scenarios.
     */
    public WebhookUrlValidator(DnsResolver dnsResolver) {
        this.dnsResolver = dnsResolver;
    }

    public void validate(String urlString) {
        if (urlString == null || urlString.isBlank()) {
            throw new SsrfBlockedException("Webhook URL must not be blank");
        }

        URI uri;
        try {
            uri = URI.create(urlString);
        } catch (IllegalArgumentException e) {
            throw new SsrfBlockedException("Invalid webhook URL: " + urlString);
        }

        // Must be HTTPS
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new SsrfBlockedException("Webhook URL must use HTTPS, got: " + uri.getScheme());
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new SsrfBlockedException("Webhook URL has no host");
        }

        // Block localhost by name
        if (host.equalsIgnoreCase("localhost")) {
            throw new SsrfBlockedException("Webhook URL targets localhost — SSRF blocked");
        }

        // Block raw IPv6 literals in the host (e.g. [::1] in URI → host = ::1)
        String normalizedHost = host.startsWith("[") && host.endsWith("]")
            ? host.substring(1, host.length() - 1) : host;
        if (BLOCKED_IPV6_LITERALS.contains(normalizedHost.toLowerCase())) {
            throw new SsrfBlockedException("Webhook URL targets blocked IPv6 address: " + host);
        }

        // Resolve hostname via injected DnsResolver (re-resolves on every call)
        try {
            InetAddress addr = dnsResolver.resolve(host);
            String ip = addr.getHostAddress();
            checkIpBlocklist(ip, host);
        } catch (UnknownHostException e) {
            // Unknown host — fail closed (reject)
            throw new SsrfBlockedException("Webhook URL host cannot be resolved: " + host);
        }
    }

    private void checkIpBlocklist(String ip, String host) {
        // IPv6 exact-match check (normalized form)
        String ipLower = ip.toLowerCase();
        if (BLOCKED_IPV6_LITERALS.contains(ipLower)) {
            throw new SsrfBlockedException("Webhook URL resolves to blocked IPv6 address: " + host);
        }

        if (RFC1918_10.matcher(ip).matches()) {
            throw new SsrfBlockedException("Webhook URL resolves to RFC1918 range 10.x: " + host);
        }
        if (RFC1918_172.matcher(ip).matches()) {
            throw new SsrfBlockedException("Webhook URL resolves to RFC1918 range 172.16-31.x: " + host);
        }
        if (RFC1918_192.matcher(ip).matches()) {
            throw new SsrfBlockedException("Webhook URL resolves to RFC1918 range 192.168.x: " + host);
        }
        if (LOOPBACK_127.matcher(ip).matches()) {
            throw new SsrfBlockedException("Webhook URL resolves to loopback 127.x: " + host);
        }
        if (LINK_LOCAL.matcher(ip).matches()) {
            throw new SsrfBlockedException(
                "Webhook URL resolves to link-local 169.254.x (cloud metadata?): " + host);
        }
    }

    public static class SsrfBlockedException extends RuntimeException {
        public SsrfBlockedException(String message) {
            super(message);
        }
    }
}
