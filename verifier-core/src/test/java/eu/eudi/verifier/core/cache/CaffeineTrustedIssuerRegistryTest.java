package eu.eudi.verifier.core.cache;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;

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

    @Test
    void loadFrom_populatesCacheFromTrustListJson() throws Exception {
        String trustListJson = """
            {
              "issuers": [
                {"did": "did:ebsi:abc123", "publicKey": "keyA"},
                {"did": "did:key:xyz456", "publicKey": "keyB"}
              ]
            }
            """;

        HttpServer server = startJsonServer(trustListJson, 200);
        try {
            int port = server.getAddress().getPort();
            var registry = new CaffeineTrustedIssuerRegistry(
                issuer -> false,
                wallet -> false
            );

            int count = registry.loadFrom(new URL("http://localhost:" + port + "/trust-list"));

            assertEquals(2, count);
            assertTrue(registry.isTrusted("did:ebsi:abc123"));
            assertTrue(registry.isTrusted("did:key:xyz456"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void loadFrom_returnsZeroAndKeepsCacheOnHttpError() throws Exception {
        HttpServer server = startJsonServer("Server Error", 500);
        try {
            int port = server.getAddress().getPort();
            var registry = new CaffeineTrustedIssuerRegistry(
                issuer -> issuer.equals("did:existing:issuer"),
                wallet -> false
            );
            // Warm up the cache with a known-trusted issuer via the loader
            assertTrue(registry.isTrusted("did:existing:issuer"));

            int count = registry.loadFrom(new URL("http://localhost:" + port + "/trust-list"));

            assertEquals(0, count);
            // Stale cache entry must still be present (fail-open)
            assertTrue(registry.isTrusted("did:existing:issuer"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void loadFrom_returnsZeroAndKeepsCacheOnConnectionFailure() throws Exception {
        var registry = new CaffeineTrustedIssuerRegistry(
            issuer -> issuer.equals("did:stale:issuer"),
            wallet -> false
        );
        assertTrue(registry.isTrusted("did:stale:issuer"));

        // Port 1 is almost certainly not listening
        int count = registry.loadFrom(new URL("http://localhost:1/trust-list"));

        assertEquals(0, count);
        // Stale cache entry kept — fail-open
        assertTrue(registry.isTrusted("did:stale:issuer"));
    }

    @Test
    void loadFrom_returnsZeroForEmptyIssuersList() throws Exception {
        String trustListJson = """
            {
              "issuers": []
            }
            """;

        HttpServer server = startJsonServer(trustListJson, 200);
        try {
            int port = server.getAddress().getPort();
            var registry = new CaffeineTrustedIssuerRegistry(
                issuer -> false,
                wallet -> false
            );

            int count = registry.loadFrom(new URL("http://localhost:" + port + "/trust-list"));

            assertEquals(0, count);
        } finally {
            server.stop(0);
        }
    }

    private HttpServer startJsonServer(String body, int statusCode) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        byte[] responseBytes = body.getBytes(StandardCharsets.UTF_8);
        server.createContext("/trust-list", exchange -> {
            exchange.sendResponseHeaders(statusCode, responseBytes.length);
            try (var os = exchange.getResponseBody()) {
                os.write(responseBytes);
            }
        });
        server.start();
        return server;
    }
}
