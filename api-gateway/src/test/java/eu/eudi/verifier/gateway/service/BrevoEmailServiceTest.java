package eu.eudi.verifier.gateway.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link BrevoEmailService}.
 *
 * <p>The {@link HttpClient} is injected via {@link ReflectionTestUtils} so that
 * no real HTTP calls are made. Tests verify the no-op and exception-swallowing
 * contracts without reaching the Brevo API.
 */
@DisplayName("BrevoEmailService — no-op when unconfigured, swallows HTTP errors")
class BrevoEmailServiceTest {

    private BrevoEmailService service;
    private HttpClient mockHttpClient;

    @BeforeEach
    void setUp() {
        service = new BrevoEmailService();
        mockHttpClient = mock(HttpClient.class);
        // Inject the mock HttpClient in place of the real one
        ReflectionTestUtils.setField(service, "httpClient", mockHttpClient);
    }

    // ── No-op when API key is blank ───────────────────────────────────────────

    @Test
    @DisplayName("sendWelcomeEmail — no HTTP call when apiKey is blank")
    void sendWelcomeEmail_blankApiKey_noHttpCall() {
        ReflectionTestUtils.setField(service, "apiKey", "");
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",  "EUDI Verifier");

        // Direct call (bypasses @Async)
        service.sendWelcomeEmail("user@example.com", "Acme Corp", "sk_live_testkey");

        verifyNoInteractions(mockHttpClient);
    }

    @Test
    @DisplayName("sendPaymentFailedEmail — no HTTP call when apiKey is blank")
    void sendPaymentFailedEmail_blankApiKey_noHttpCall() {
        ReflectionTestUtils.setField(service, "apiKey", "");
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",  "EUDI Verifier");

        service.sendPaymentFailedEmail("user@example.com", "Acme Corp", "starter");

        verifyNoInteractions(mockHttpClient);
    }

    @Test
    @DisplayName("sendWelcomeEmail — no HTTP call when apiKey is null")
    void sendWelcomeEmail_nullApiKey_noHttpCall() {
        ReflectionTestUtils.setField(service, "apiKey", null);
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",  "EUDI Verifier");

        service.sendWelcomeEmail("user@example.com", "Acme Corp", "sk_live_testkey");

        verifyNoInteractions(mockHttpClient);
    }

    // ── Exception swallowing ──────────────────────────────────────────────────

    @Test
    @DisplayName("sendWelcomeEmail — HTTP failure is swallowed, exception not rethrown")
    @SuppressWarnings("unchecked")
    void sendWelcomeEmail_httpFailure_exceptionSwallowed() throws Exception {
        ReflectionTestUtils.setField(service, "apiKey",     "brevo-test-key");
        ReflectionTestUtils.setField(service, "fromEmail",  "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",   "EUDI Verifier");

        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
            .thenThrow(new java.io.IOException("Connection refused"));

        // Must not throw — exception must be swallowed internally
        service.sendWelcomeEmail("user@example.com", "Acme Corp", "sk_live_testkey");
    }

    @Test
    @DisplayName("sendPaymentFailedEmail — HTTP failure is swallowed, exception not rethrown")
    @SuppressWarnings("unchecked")
    void sendPaymentFailedEmail_httpFailure_exceptionSwallowed() throws Exception {
        ReflectionTestUtils.setField(service, "apiKey",     "brevo-test-key");
        ReflectionTestUtils.setField(service, "fromEmail",  "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",   "EUDI Verifier");

        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
            .thenThrow(new java.io.IOException("Timeout"));

        // Must not throw
        service.sendPaymentFailedEmail("user@example.com", "Acme Corp", "growth");
    }

    @Test
    @DisplayName("sendWelcomeEmail — HTTP 500 response is handled gracefully without throw")
    @SuppressWarnings("unchecked")
    void sendWelcomeEmail_http500_handledGracefully() throws Exception {
        ReflectionTestUtils.setField(service, "apiKey",     "brevo-test-key");
        ReflectionTestUtils.setField(service, "fromEmail",  "noreply@eudi-verifier.eu");
        ReflectionTestUtils.setField(service, "fromName",   "EUDI Verifier");

        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(500);
        when(mockResponse.body()).thenReturn("Internal Server Error");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
            .thenReturn(mockResponse);

        // Must not throw — 500 is logged but swallowed
        service.sendWelcomeEmail("user@example.com", "Acme Corp", "sk_live_testkey");
    }
}
