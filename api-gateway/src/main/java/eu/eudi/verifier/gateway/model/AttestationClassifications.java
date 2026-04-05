package eu.eudi.verifier.gateway.model;

import java.util.List;

public record AttestationClassifications(
    AttestationIdentifiers pid,
    AttestationIdentifiers qeaa,
    AttestationIdentifiers pubeaa,
    List<EAAAttestationClassification> eaa
) {}
