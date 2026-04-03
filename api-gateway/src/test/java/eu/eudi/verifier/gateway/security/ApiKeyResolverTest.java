package eu.eudi.verifier.gateway.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeyResolverTest {

    private final ApiKeyResolver resolver = new ApiKeyResolver();

    @Test
    void sha256HashIsConsistent() {
        String hash1 = resolver.sha256Hex("sk_test_abc123");
        String hash2 = resolver.sha256Hex("sk_test_abc123");
        assertEquals(hash1, hash2);
    }

    @Test
    void sha256HashIsHex64Chars() {
        String hash = resolver.sha256Hex("any-key");
        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]+"));
    }

    @Test
    void differentKeysProduceDifferentHashes() {
        assertNotEquals(
            resolver.sha256Hex("key-a"),
            resolver.sha256Hex("key-b")
        );
    }

    @Test
    void resolveReturnsEmptyForBlankKey() {
        assertTrue(resolver.resolve("").isEmpty());
        assertTrue(resolver.resolve(null).isEmpty());
    }

    @Test
    void resolveReturnsContextForValidKey() {
        var ctx = resolver.resolve("sk_test_anykey");
        assertTrue(ctx.isPresent());
        assertNotNull(ctx.get().tenantId());
    }
}
