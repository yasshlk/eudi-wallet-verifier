package eu.eudi.verifier.gateway.model;

import java.util.List;

public record EAAAttestationClassification(
    String useCase,
    List<String> vcts,
    List<String> docTypes
) {}
