/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller.conformance;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A single ARF 1.4 conformance check result.
 *
 * <p>{@code detail} is {@code null} when the check passes; it carries a short
 * human-readable explanation when the check fails.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConformanceCheckItem(
    String id,
    String name,
    boolean passed,
    String detail
) {

    /** Convenience factory for a passing check. */
    public static ConformanceCheckItem pass(String id, String name) {
        return new ConformanceCheckItem(id, name, true, null);
    }

    /** Convenience factory for a failing check. */
    public static ConformanceCheckItem fail(String id, String name, String detail) {
        return new ConformanceCheckItem(id, name, false, detail);
    }
}
