package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.HashMap;
import java.util.Map;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PresentationEvent(
    long timestamp,
    String event,
    Actor actor,
    @JsonIgnore Map<String, Object> additionalProperties
) {
    public PresentationEvent(long timestamp, String event, Actor actor) {
        this(timestamp, event, actor, new HashMap<>());
    }

    @JsonAnyGetter
    public Map<String, Object> getAdditionalProperties() { return additionalProperties; }

    @JsonAnySetter
    public void setAdditionalProperty(String key, Object value) {
        additionalProperties.put(key, value);
    }
}
