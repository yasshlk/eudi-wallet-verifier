/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.security;

/**
 * Immutable per-request tenant descriptor plus thread-local environment context.
 *
 * <p>The record fields carry the tenant's identity and plan. The static
 * {@link ThreadLocal} fields ({@code tenantHolder} and {@code environmentHolder})
 * carry request-scoped state set by {@link ApiKeyResolver} and cleared by the
 * security filter after each request.
 */
public record TenantContext(
    String tenantId,
    String tenantSlug,
    String plan,
    long monthlyQuota
) {

    // ── Thread-local request context ────────────────────────────────────────

    private static final ThreadLocal<String> tenantHolder = new ThreadLocal<>();
    private static final ThreadLocal<String> environmentHolder = new ThreadLocal<>();

    /** Store the current-request tenant ID in the thread-local. */
    public static void setTenantId(String tenantId) {
        tenantHolder.set(tenantId);
    }

    /** Return the current-request tenant ID, or {@code null} if not set. */
    public static String getCurrentTenantId() {
        return tenantHolder.get();
    }

    /** Store the current-request environment ({@code "PRODUCTION"} or {@code "SANDBOX"}) in the thread-local. */
    public static void setEnvironment(String env) {
        environmentHolder.set(env);
    }

    /** Return the current-request environment, or {@code null} if not set. */
    public static String getEnvironment() {
        return environmentHolder.get();
    }

    /**
     * Returns {@code true} when the current request was authenticated with a
     * SANDBOX API key. Sandbox verifications never consume quota.
     */
    public static boolean isSandbox() {
        return "SANDBOX".equals(getEnvironment());
    }

    /**
     * Clear all thread-local state for the current request.
     * Must be called in a finally block by the security filter to prevent leaks.
     */
    public static void clear() {
        tenantHolder.remove();
        environmentHolder.remove();
    }
}
