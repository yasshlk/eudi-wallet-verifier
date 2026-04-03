package eu.eudi.verifier.gateway.security;

public record TenantContext(
    String tenantId,
    String tenantSlug,
    String plan,
    long monthlyQuota
) {}
