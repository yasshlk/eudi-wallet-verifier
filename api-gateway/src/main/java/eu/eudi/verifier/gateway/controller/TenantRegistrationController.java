package eu.eudi.verifier.gateway.controller;

import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.service.BrevoEmailService;
import eu.eudi.verifier.gateway.service.StripeService;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * Public self-serve tenant onboarding endpoint.
 *
 * <p>{@code POST /tenants/register} requires no authentication — it is the entry
 * point for new customers. The raw API key is returned exactly once in the 201
 * response and never stored; subsequent logins use the hashed form in {@code api_keys}.
 *
 * <p>Email addresses are never logged at DEBUG or INFO level (GDPR).
 */
@RestController
@RequestMapping("/tenants")
public class TenantRegistrationController {

    private static final Logger log = LoggerFactory.getLogger(TenantRegistrationController.class);

    private static final String EMAIL_ALREADY_REGISTERED = "EMAIL_ALREADY_REGISTERED";
    private static final String AUDIT_HMAC_PLACEHOLDER = "0000000000000000000000000000000000000000000000000000000000000000";

    private final JdbcTemplate jdbc;
    private final StripeService stripeService;
    private final BrevoEmailService brevoEmailService;
    private final VerifierProperties properties;
    private final ApiKeyResolver apiKeyResolver;

    public TenantRegistrationController(
            JdbcTemplate jdbc,
            StripeService stripeService,
            BrevoEmailService brevoEmailService,
            VerifierProperties properties,
            ApiKeyResolver apiKeyResolver) {
        this.jdbc = jdbc;
        this.stripeService = stripeService;
        this.brevoEmailService = brevoEmailService;
        this.properties = properties;
        this.apiKeyResolver = apiKeyResolver;
    }

    // ── Request / Response DTOs ───────────────────────────────────────────────

    public record RegistrationRequest(
        @NotBlank String companyName,
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "^(starter|growth|scale)$",
                           message = "plan must be starter, growth, or scale")
        String plan,
        String redirectUri
    ) {}

    public record RegistrationResponse(
        String tenantId,
        String apiKey,
        String plan,
        String message
    ) {}

    // ── Endpoint ──────────────────────────────────────────────────────────────

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegistrationRequest request) {

        // 1. Check for duplicate email (V010 adds 'email' column to tenants)
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tenants WHERE email = ?",
            Integer.class,
            request.email());
        if (count != null && count > 0) {
            log.warn("Registration attempted for already-registered email (masked)");
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", EMAIL_ALREADY_REGISTERED));
        }

        // 2. Create tenant
        String tenantId = UUID.randomUUID().toString();
        String slug = generateSlug(request.companyName(), tenantId);
        jdbc.update("""
            INSERT INTO tenants(id, slug, name, plan, plan_name, email, created_at)
            VALUES (?::uuid, ?, ?, ?, ?, ?, NOW())
            """,
            tenantId,
            slug,
            request.companyName(),
            request.plan(),
            request.plan(),
            request.email()
        );
        log.info("Tenant created: id={} plan={}", tenantId, request.plan());

        // 3. Create initial API key
        String rawKey = "sk_live_" + UUID.randomUUID().toString().replace("-", "");
        String keyHash = apiKeyResolver.sha256Hex(rawKey);
        String keyPrefix = rawKey.substring(0, Math.min(8, rawKey.length()));
        String keyId = UUID.randomUUID().toString();

        jdbc.update("""
            INSERT INTO api_keys(id, tenant_id, key_hash, key_prefix, label, created_at)
            VALUES (?::uuid, ?::uuid, ?, ?, ?, NOW())
            """,
            keyId,
            tenantId,
            keyHash,
            keyPrefix,
            "Default key"
        );

        // 4. Stripe onboarding (skip gracefully if disabled)
        boolean stripeEnabled = properties.stripe() != null
            && properties.stripe().secretKey() != null
            && !properties.stripe().secretKey().isBlank();

        if (stripeEnabled) {
            try {
                stripeService.createCustomerAndSubscription(
                    tenantId, request.email(), request.companyName(), request.plan());
            } catch (Exception ex) {
                log.error("Stripe onboarding failed for tenant={}: {}", tenantId, ex.getMessage());
                // Non-fatal — tenant can complete onboarding later
            }
        }

        // 5. Welcome email (async, never fails caller)
        brevoEmailService.sendWelcomeEmail(request.email(), request.companyName(), rawKey);

        // 6. Audit log
        writeAuditLog(tenantId, "TENANT_REGISTERED");

        // 7. Return 201 with the raw API key (shown only once)
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegistrationResponse(
            tenantId,
            rawKey,
            request.plan(),
            "Welcome to EUDI Verifier. Store your API key securely — it won't be shown again."
        ));
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String generateSlug(String companyName, String tenantId) {
        String base = companyName
            .toLowerCase()
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-|-$", "");
        if (base.isBlank()) {
            base = "tenant";
        }
        // Append short suffix to guarantee uniqueness
        String suffix = tenantId.replace("-", "").substring(0, 6);
        return base + "-" + suffix;
    }

    private void writeAuditLog(String tenantId, String action) {
        try {
            jdbc.update("""
                INSERT INTO audit_log(tenant_id, event_type, actor, hmac_sig, created_at)
                VALUES (?::uuid, ?, ?, ?, NOW())
                """,
                tenantId,
                action,
                "self-serve-registration",
                AUDIT_HMAC_PLACEHOLDER
            );
        } catch (Exception ex) {
            log.error("Failed to write audit log for tenant={}: {}", tenantId, ex.getMessage());
        }
    }
}
