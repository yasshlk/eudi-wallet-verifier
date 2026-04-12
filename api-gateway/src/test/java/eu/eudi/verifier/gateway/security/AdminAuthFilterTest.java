package eu.eudi.verifier.gateway.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AdminAuthFilter — admin key validation")
class AdminAuthFilterTest {

    private static final String RAW_KEY = "super-secret-admin-key";
    private static final String KEY_HASH = sha256(RAW_KEY);

    @Test
    @DisplayName("missing X-Admin-Key header returns 403")
    void missingHeader_returns403() throws Exception {
        var filter = new AdminAuthFilter(KEY_HASH);
        var req = adminRequest(null);
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertEquals(403, res.getStatus());
    }

    @Test
    @DisplayName("wrong key returns 403")
    void wrongKey_returns403() throws Exception {
        var filter = new AdminAuthFilter(KEY_HASH);
        var req = adminRequest("wrong-key");
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertEquals(403, res.getStatus());
    }

    @Test
    @DisplayName("correct key passes through to next filter")
    void correctKey_passesThrough() throws Exception {
        var filter = new AdminAuthFilter(KEY_HASH);
        var req = adminRequest(RAW_KEY);
        var res = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(req, res, chain);
        assertNotNull(chain.getRequest(), "Filter chain must have been called");
        assertEquals(200, res.getStatus());
    }

    @Test
    @DisplayName("non-admin path is not filtered")
    void nonAdminPath_skipsFilter() throws Exception {
        var filter = new AdminAuthFilter(KEY_HASH);
        var req = new MockHttpServletRequest("GET", "/v1/verifications");
        var res = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(req, res, chain);
        assertNotNull(chain.getRequest());
    }

    @Test
    @DisplayName("unconfigured hash blocks all admin access")
    void unconfiguredHash_blocks() throws Exception {
        var filter = new AdminAuthFilter(""); // no hash configured
        var req = adminRequest(RAW_KEY);
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertEquals(403, res.getStatus());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private MockHttpServletRequest adminRequest(String key) {
        var req = new MockHttpServletRequest("GET", "/admin/tenants");
        if (key != null) req.addHeader("X-Admin-Key", key);
        return req;
    }

    private static String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
