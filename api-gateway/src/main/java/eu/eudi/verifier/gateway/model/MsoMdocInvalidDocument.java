package eu.eudi.verifier.gateway.model;

import java.util.List;

public record MsoMdocInvalidDocument(
    int index,
    String documentType,
    List<MsoMdocDocumentError> errors
) {}
