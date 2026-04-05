package eu.eudi.verifier.gateway.model;

import java.util.Map;

public record MsoMdocDocument(
    String docType,
    Map<String, Object> attributes
) {}
