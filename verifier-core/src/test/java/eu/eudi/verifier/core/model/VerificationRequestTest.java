package eu.eudi.verifier.core.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VerificationRequestTest {

    @Test
    void canConstructWithAllFields() {
        var inputDescriptor = new VerificationRequest.InputDescriptor(
            "id-1", "Verify age", List.of("given_name", "family_name", "birthdate"));
        var definition = new VerificationRequest.PresentationDefinition(
            "def-1", List.of(inputDescriptor));
        var request = new VerificationRequest(
            "tenant-abc", "nonce-xyz", "https://rp.example.com/cb", definition);

        assertEquals("tenant-abc", request.tenantId());
        assertEquals("nonce-xyz", request.nonce());
        assertEquals("https://rp.example.com/cb", request.redirectUri());
        assertNotNull(request.presentationDefinition());
        assertEquals("def-1", request.presentationDefinition().id());
        assertEquals(1, request.presentationDefinition().inputDescriptors().size());
        assertEquals("id-1", request.presentationDefinition().inputDescriptors().get(0).id());
        assertEquals("Verify age", request.presentationDefinition().inputDescriptors().get(0).purpose());
        assertEquals(3, request.presentationDefinition().inputDescriptors().get(0).requiredAttributes().size());
    }

    @Test
    void canConstructWithNullDefinition() {
        var request = new VerificationRequest("t1", "n1", "https://example.com", null);
        assertNull(request.presentationDefinition());
    }
}
