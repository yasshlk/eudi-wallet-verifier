package eu.eudi.verifier.gateway.model;

import java.util.List;

public record AttestationIdentifiers(
    List<String> vcts,
    List<String> docTypes
) {}
