package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Profile {
    OPENID4VP("openid4vp"),
    HAIP("haip");

    private final String value;

    Profile(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }
}
