/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import java.time.Instant;
import java.util.List;

/**
 * Published by {@link TrustListService} when at least one trust anchor transitions
 * to a revoked / withdrawn / suspended / deprecated status between two successive
 * LOTL snapshots.
 *
 * <p>This is a plain application event — it carries no Spring context. Listeners
 * receive it via {@link org.springframework.context.event.EventListener}.
 */
public class TrustAnchorRevokedEvent {

    private final List<String> revokedServiceIds;
    private final Instant detectedAt;

    public TrustAnchorRevokedEvent(List<String> revokedServiceIds, Instant detectedAt) {
        this.revokedServiceIds = List.copyOf(revokedServiceIds);
        this.detectedAt = detectedAt;
    }

    public List<String> getRevokedServiceIds() {
        return revokedServiceIds;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }
}
