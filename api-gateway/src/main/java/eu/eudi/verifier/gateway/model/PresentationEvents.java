package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PresentationEvents(
    String transactionId,
    long lastUpdated,
    List<PresentationEvent> events
) {}
