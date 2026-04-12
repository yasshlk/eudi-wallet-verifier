package eu.eudi.verifier.gateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * Brevo (formerly Sendinblue) Transactional Email service.
 *
 * <p>All send methods are {@code @Async} — they never block the request thread
 * and never propagate exceptions to callers. When {@code brevo.api-key} is blank
 * the service no-ops silently (dev mode).
 *
 * <p>Email addresses are never logged at DEBUG or INFO level (GDPR).
 */
@Service
public class BrevoEmailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailService.class);

    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    @Value("${brevo.api-key:}")
    private String apiKey;

    @Value("${brevo.from-email:noreply@eudi-verifier.eu}")
    private String fromEmail;

    @Value("${brevo.from-name:EUDI Verifier}")
    private String fromName;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    /**
     * Sends a welcome email to a newly registered tenant.
     * The raw API key is included once — callers must have already stored it or displayed it.
     */
    @Async("stripeTaskExecutor")
    public void sendWelcomeEmail(String toEmail, String companyName, String rawApiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Brevo API key not configured — skipping welcome email");
            return;
        }

        String subject = "Welcome to EUDI Verifier — your API key";
        String htmlContent = buildWelcomeHtml(companyName, rawApiKey);

        sendEmail(toEmail, companyName, subject, htmlContent);
    }

    /**
     * Sends a payment-failed notification to a tenant.
     */
    @Async("stripeTaskExecutor")
    public void sendPaymentFailedEmail(String toEmail, String companyName, String planName) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Brevo API key not configured — skipping payment-failed email");
            return;
        }

        String subject = "Action required: payment failed for your EUDI Verifier subscription";
        String htmlContent = buildPaymentFailedHtml(companyName, planName);

        sendEmail(toEmail, companyName, subject, htmlContent);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void sendEmail(String toEmail, String toName, String subject, String htmlContent) {
        String body = buildRequestBody(toEmail, toName, subject, htmlContent);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BREVO_API_URL))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Brevo email sent: subject=\"{}\" status={}", subject, response.statusCode());
            } else {
                log.error("Brevo email send failed: subject=\"{}\" status={} body={}",
                    subject, response.statusCode(), response.body());
            }
        } catch (Exception ex) {
            // Never propagate — email failure must not affect caller
            log.error("Brevo HTTP call failed: subject=\"{}\": {}", subject, ex.getMessage());
        }
    }

    private String buildRequestBody(
            String toEmail, String toName, String subject, String htmlContent) {
        // Build JSON manually to avoid an extra JSON library dependency.
        // Escape sequences handled for known safe strings (company names may contain quotes).
        String escapedToEmail = escapeJson(toEmail);
        String escapedToName  = escapeJson(toName);
        String escapedSubject = escapeJson(subject);
        String escapedFrom    = escapeJson(fromEmail);
        String escapedFromName = escapeJson(fromName);
        String escapedHtml    = escapeJson(htmlContent);

        return """
            {
              "sender": {"name": "%s", "email": "%s"},
              "to": [{"email": "%s", "name": "%s"}],
              "subject": "%s",
              "htmlContent": "%s"
            }
            """.formatted(
                escapedFromName, escapedFrom,
                escapedToEmail, escapedToName,
                escapedSubject,
                escapedHtml);
    }

    private String buildWelcomeHtml(String companyName, String rawApiKey) {
        String safeCompany = htmlEscape(companyName);
        String safeKey = htmlEscape(rawApiKey);
        return """
            <html><body>
            <h1>Welcome to EUDI Verifier, %s!</h1>
            <p>Your account has been created successfully.</p>
            <p><strong>Your API key (shown only once):</strong></p>
            <pre style="background:#f4f4f4;padding:12px;border-radius:4px;">%s</pre>
            <p>Store it securely — it will not be shown again.</p>
            <p>Get started: <a href="https://docs.eudi-verifier.eu">API Documentation</a></p>
            <hr/>
            <p style="font-size:12px;color:#666;">
              EUDI Verifier SaaS &mdash; eIDAS 2.0 credential verification
            </p>
            </body></html>
            """.formatted(safeCompany, safeKey);
    }

    private String buildPaymentFailedHtml(String companyName, String planName) {
        String safeCompany = htmlEscape(companyName);
        String safePlan = htmlEscape(planName);
        return """
            <html><body>
            <h1>Payment failed for %s</h1>
            <p>We were unable to process your payment for the <strong>%s</strong> plan.</p>
            <p>Your account has been temporarily suspended. Please update your payment method
               to restore access.</p>
            <p><a href="https://app.eudi-verifier.eu/billing">Update Payment Method</a></p>
            <hr/>
            <p style="font-size:12px;color:#666;">
              EUDI Verifier SaaS &mdash; eIDAS 2.0 credential verification
            </p>
            </body></html>
            """.formatted(safeCompany, safePlan);
    }

    /** Minimal JSON string escaping for dynamic values. */
    private String escapeJson(String value) {
        if (value == null) return "";
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    /** Minimal HTML escaping to prevent XSS in email bodies. */
    private String htmlEscape(String value) {
        if (value == null) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }
}
