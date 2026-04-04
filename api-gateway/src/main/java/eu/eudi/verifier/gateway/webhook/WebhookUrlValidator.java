package eu.eudi.verifier.gateway.webhook;

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * Validates webhook URLs to prevent SSRF attacks.
 *
 * Blocks:
 * - RFC 1918 private ranges: 10.x.x.x, 172.16-31.x.x, 192.168.x.x
 * - Loopback: 127.x.x.x, ::1
 * - Link-local: 169.254.x.x (AWS metadata, etc.)
 * - Non-HTTPS schemes
 * - Localhost hostnames
 */
@Component
public class WebhookUrlValidator {

    private static final Pattern RFC1918_10 = Pattern.compile("^10\\..+");
    private static final Pattern RFC1918_172 = Pattern.compile("^172\\.(1[6-9]|2[0-9]|3[01])\\..+");
    private static final Pattern RFC1918_192 = Pattern.compile("^192\\.168\\..+");
    private static final Pattern LOOPBACK_127 = Pattern.compile("^127\\..+");
    private static final Pattern LINK_LOCAL = Pattern.compile("^169\\.254\\..+");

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
        if (host.equalsIgnoreCase("localhost") || host.equals("::1")) {
            throw new SsrfBlockedException("Webhook URL targets localhost — SSRF blocked");
        }

        // Resolve and check the IP
        try {
            InetAddress addr = InetAddress.getByName(host);
            String ip = addr.getHostAddress();
            checkIpBlocklist(ip, host);
        } catch (UnknownHostException e) {
            // Unknown host — fail closed (reject)
            throw new SsrfBlockedException("Webhook URL host cannot be resolved: " + host);
        }
    }

    private void checkIpBlocklist(String ip, String host) {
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
            throw new SsrfBlockedException("Webhook URL resolves to link-local 169.254.x (cloud metadata?): " + host);
        }
    }

    public static class SsrfBlockedException extends RuntimeException {
        public SsrfBlockedException(String message) {
            super(message);
        }
    }
}
