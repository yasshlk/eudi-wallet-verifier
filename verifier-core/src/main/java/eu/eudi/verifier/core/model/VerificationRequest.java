package eu.eudi.verifier.core.model;

import java.util.List;

/**
 * Immutable representation of what a tenant wants to verify.
 * Contains the presentation definition (which attributes to request).
 */
public record VerificationRequest(
    String tenantId,
    String nonce,
    String redirectUri,
    PresentationDefinition presentationDefinition
) {
    public record PresentationDefinition(
        String id,
        List<InputDescriptor> inputDescriptors
    ) {}

    public record InputDescriptor(
        String id,
        String purpose,
        List<String> requiredAttributes
    ) {}
}
