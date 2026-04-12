package eu.eudi.verifier.gateway.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Servlet filter that guards all {@code /admin/**} routes.
 *
 * <p>Callers must supply {@code X-Admin-Key} with the raw admin secret.
 * The filter hashes it with SHA-256 and compares against {@code ADMIN_API_KEY_HASH}
 * using constant-time equality to prevent timing attacks.
 *
 * <p>If {@code ADMIN_API_KEY_HASH} is not configured, all admin requests are rejected.
 * Spring Boot auto-registers this bean because it extends {@link OncePerRequestFilter}.
 */
@Component
public class AdminAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AdminAuthFilter.class);

    private final String adminKeyHash;

    public AdminAuthFilter(@Value("${ADMIN_API_KEY_HASH:}") String adminKeyHash) {
        this.adminKeyHash = adminKeyHash;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/admin/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        String rawKey = request.getHeader("X-Admin-Key");
        if (rawKey == null || rawKey.isBlank()) {
            writeError(response, 403, "Missing X-Admin-Key header");
            return;
        }

        if (adminKeyHash == null || adminKeyHash.isBlank()) {
            log.warn("ADMIN_API_KEY_HASH not configured — admin endpoints disabled");
            writeError(response, 403, "Admin access not configured");
            return;
        }

        String providedHash = sha256(rawKey);
        if (!MessageDigest.isEqual(
                providedHash.getBytes(StandardCharsets.UTF_8),
                adminKeyHash.getBytes(StandardCharsets.UTF_8))) {
            log.warn("Invalid admin key attempt from {}", request.getRemoteAddr());
            writeError(response, 403, "Invalid admin key");
            return;
        }

        chain.doFilter(request, response);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }

    private String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
