package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ResponseMode {
    DIRECT_POST("direct_post"),
    DIRECT_POST_JWT("direct_post.jwt");

    private final String value;

    ResponseMode(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }
}
