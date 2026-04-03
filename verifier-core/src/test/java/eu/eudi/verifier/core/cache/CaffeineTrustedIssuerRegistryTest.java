package eu.eudi.verifier.core.cache;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CaffeineTrustedIssuerRegistryTest {

    @Test
    void returnsTrueForKnownTrustedIssuer() {
        var registry = new CaffeineTrustedIssuerRegistry(
            issuer -> issuer.startsWith("did:x509:"),
            wallet -> true
        );
        assertTrue(registry.isTrusted("did:x509:0:sha256:abc123"));
    }

    @Test
    void returnsFalseForUntrustedIssuer() {
        var registry = new CaffeineTrustedIssuerRegistry(
            issuer -> false,
            wallet -> true
        );
        assertFalse(registry.isTrusted("did:example:untrusted"));
    }

    @Test
    void failsOpen_whenLoaderThrows() {
        var registry = new CaffeineTrustedIssuerRegistry(
            issuer -> { throw new RuntimeException("Trusted List unreachable"); },
            wallet -> true
        );
        // Fail-open policy: return true when Trusted List is down
        assertTrue(registry.isTrusted("did:x509:0:sha256:any"));
    }

    @Test
    void invalidateRemovesEntry() {
        int[] callCount = {0};
        var registry = new CaffeineTrustedIssuerRegistry(
            issuer -> { callCount[0]++; return true; },
            wallet -> true
        );
        registry.isTrusted("did:x509:test");
        registry.invalidateIssuer("did:x509:test");
        registry.isTrusted("did:x509:test");
        assertEquals(2, callCount[0]);
    }
}
