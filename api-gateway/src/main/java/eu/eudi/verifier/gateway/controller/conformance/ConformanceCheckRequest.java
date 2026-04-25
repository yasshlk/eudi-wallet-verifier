/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller.conformance;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request body for {@code POST /public/conformance/check}.
 *
 * <p>{@code format} is optional. When absent the service auto-detects SD-JWT
 * by looking for the {@code ~} separator in the token string.
 */
public record ConformanceCheckRequest(
    @JsonProperty("vpToken")  String vpToken,
    @JsonProperty("format")   String format
) {}
