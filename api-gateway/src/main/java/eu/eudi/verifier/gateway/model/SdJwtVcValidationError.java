package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SdJwtVcValidationError(
    SdJwtVcValidationErrorCode error,
    String description,
    String cause
) {}
