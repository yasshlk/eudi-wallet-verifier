package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ValidateMsoMdocDeviceResponse(
    String deviceResponse,
    String issuerChain
) {}
