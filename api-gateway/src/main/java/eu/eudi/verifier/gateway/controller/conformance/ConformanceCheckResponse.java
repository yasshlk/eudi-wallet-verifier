/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller.conformance;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * ARF 1.4 conformance report returned by {@code POST /public/conformance/check}.
 *
 * <p>{@code compliant} is {@code true} only when every individual check passes.
 */
public record ConformanceCheckResponse(
    @JsonProperty("compliant")     boolean compliant,
    @JsonProperty("arfVersion")    String arfVersion,
    @JsonProperty("checks")        List<ConformanceCheckItem> checks,
    @JsonProperty("testedAt")      Instant testedAt,
    @JsonProperty("processingMs")  long processingMs
) {}
