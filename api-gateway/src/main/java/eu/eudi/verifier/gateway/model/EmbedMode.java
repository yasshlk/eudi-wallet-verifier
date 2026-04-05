package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum EmbedMode {
    BY_VALUE("by_value"),
    BY_REFERENCE("by_reference");

    private final String value;

    EmbedMode(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }
}
