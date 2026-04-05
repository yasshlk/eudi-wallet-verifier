package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RequestUriMethod {
    GET("get"),
    POST("post"),
    POST_GET("post_get");

    private final String value;

    RequestUriMethod(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }
}
