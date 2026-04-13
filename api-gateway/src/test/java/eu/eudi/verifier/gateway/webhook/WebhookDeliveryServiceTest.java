package eu.eudi.verifier.gateway.webhook;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebhookDeliveryServiceTest {

    private final WebhookDeliveryService service =
        new WebhookDeliveryService(new SimpleMeterRegistry(), new eu.eudi.verifier.gateway.service.MetricsService(new SimpleMeterRegistry()), new WebhookUrlValidator());

    @Test
    void signatureIsConsistentForSameInputs() {
        String sig1 = service.computeSignature("secret", 1712345678L, "{\"event\":\"test\"}");
        String sig2 = service.computeSignature("secret", 1712345678L, "{\"event\":\"test\"}");
        assertEquals(sig1, sig2);
    }

    @Test
    void signatureChangesWhenTimestampChanges() {
        String sig1 = service.computeSignature("secret", 1000L, "body");
        String sig2 = service.computeSignature("secret", 2000L, "body");
        assertNotEquals(sig1, sig2);
    }

    @Test
    void signatureChangesWhenSecretChanges() {
        String sig1 = service.computeSignature("secret-a", 1000L, "body");
        String sig2 = service.computeSignature("secret-b", 1000L, "body");
        assertNotEquals(sig1, sig2);
    }

    @Test
    void signatureIsHex64Chars() {
        String sig = service.computeSignature("secret", 1000L, "body");
        assertEquals(64, sig.length());
        assertTrue(sig.matches("[0-9a-f]+"));
    }
}
