/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.controller.conformance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.SignedJWT;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public, unauthenticated endpoint that checks a VP token against ARF 1.4 rules.
 *
 * <p>Implements IP-based rate limiting at 10 requests/minute per remote address
 * using Bucket4j. No API key or session is required.
 *
 * <p>JWT parsing is delegated to Nimbus JOSE+JWT (already on the classpath).
 * For SD-JWT tokens the compound token is split on {@code ~} and only the
 * Issuer-signed JWT (first part) is inspected for header/payload checks.
 */
@Tag(name = "Public Tools", description = "Free public developer utilities — no authentication required")
@RestController
@RequestMapping("/public/conformance")
public class ConformanceController {

    private static final Logger log = LoggerFactory.getLogger(ConformanceController.class);

    private static final String ARF_VERSION = "1.4";
    private static final int    RATE_LIMIT_PER_MIN = 10;

    /** One Bucket per unique remote IP address. Evicted on restart (stateless across nodes). */
    private final Map<String, Bucket> ipBuckets = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper;

    public ConformanceController(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // ── Endpoint ───────────────────────────────────────────────────────────────

    @Operation(
        summary = "ARF 1.4 conformance check",
        description = "Parses a VP token (SD-JWT VC or plain JWT) and returns an ARF 1.4 "
            + "compliance report. Free, no account required. Rate-limited to "
            + RATE_LIMIT_PER_MIN + " requests/minute per IP.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Conformance report produced"),
        @ApiResponse(responseCode = "400", description = "Token missing or unparseable"),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded"),
    })
    @PostMapping(
        path = "/check",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> check(
            @RequestBody ConformanceCheckRequest request,
            HttpServletRequest httpRequest) {

        String remoteIp = resolveClientIp(httpRequest);

        if (!acquireToken(remoteIp)) {
            log.info("Rate limit exceeded for IP {}", remoteIp);
            return ResponseEntity.status(429)
                .body(Map.of("error", "Rate limit exceeded. Try again in 60 seconds."));
        }

        if (request.vpToken() == null || request.vpToken().isBlank()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "vpToken must not be blank"));
        }

        long startNs = System.nanoTime();
        List<ConformanceCheckItem> checks = runChecks(request.vpToken(), request.format());
        long elapsedMs = Duration.ofNanos(System.nanoTime() - startNs).toMillis();

        boolean compliant = checks.stream().allMatch(ConformanceCheckItem::passed);

        return ResponseEntity.ok(new ConformanceCheckResponse(
            compliant,
            ARF_VERSION,
            checks,
            Instant.now(),
            elapsedMs
        ));
    }

    // ── Check runner ───────────────────────────────────────────────────────────

    /**
     * Runs all ARF 1.4 checks against the supplied token string and returns the
     * individual results. Never throws — failures are recorded as failing items.
     */
    private List<ConformanceCheckItem> runChecks(String rawToken, String formatHint) {
        List<ConformanceCheckItem> results = new ArrayList<>();

        // Determine if this looks like an SD-JWT (contains ~ separator)
        boolean isSdJwt = rawToken.contains("~")
            || "sd_jwt_vc".equalsIgnoreCase(formatHint)
            || "vc+sd-jwt".equalsIgnoreCase(formatHint);

        // For SD-JWT, the Issuer-signed JWT is the first ~ segment
        String jwtPart = isSdJwt ? rawToken.split("~")[0] : rawToken;

        // Try to parse with Nimbus first; fall back to raw Base64 decode
        ParsedToken parsed = parse(jwtPart);

        results.add(checkVc01Alg(parsed));
        results.add(checkVc02Nonce(parsed));
        results.add(checkVc03Iss(parsed));
        results.add(checkVc04Exp(parsed));
        results.add(checkVc05SdAlg(parsed, isSdJwt));

        return results;
    }

    // ── Individual ARF 1.4 checks ──────────────────────────────────────────────

    /** VC-01: alg header must be ES256 or ES384 */
    private ConformanceCheckItem checkVc01Alg(ParsedToken token) {
        final String id   = "VC-01";
        final String name = "Algorithm allowlist (ES256/ES384)";

        if (token.parseError() != null) {
            return ConformanceCheckItem.fail(id, name, "Token could not be parsed: " + token.parseError());
        }

        String alg = token.headerAlg();
        if (alg == null || alg.isBlank()) {
            return ConformanceCheckItem.fail(id, name, "alg header missing");
        }
        if ("ES256".equals(alg) || "ES384".equals(alg)) {
            return ConformanceCheckItem.pass(id, name);
        }
        return ConformanceCheckItem.fail(id, name,
            "alg=" + alg + " is not in the ES256/ES384 allowlist");
    }

    /** VC-02: nonce claim must be present */
    private ConformanceCheckItem checkVc02Nonce(ParsedToken token) {
        final String id   = "VC-02";
        final String name = "Nonce present";

        if (token.parseError() != null) {
            return ConformanceCheckItem.fail(id, name, "Token could not be parsed: " + token.parseError());
        }
        if (token.payload() != null && token.payload().has("nonce")) {
            return ConformanceCheckItem.pass(id, name);
        }
        return ConformanceCheckItem.fail(id, name, "nonce claim missing");
    }

    /** VC-03: iss claim must be present */
    private ConformanceCheckItem checkVc03Iss(ParsedToken token) {
        final String id   = "VC-03";
        final String name = "iss claim present";

        if (token.parseError() != null) {
            return ConformanceCheckItem.fail(id, name, "Token could not be parsed: " + token.parseError());
        }
        JsonNode iss = token.payload() != null ? token.payload().get("iss") : null;
        if (iss != null && !iss.asText().isBlank()) {
            return ConformanceCheckItem.pass(id, name);
        }
        return ConformanceCheckItem.fail(id, name, "iss claim missing or blank");
    }

    /** VC-04: exp claim must be present and must not be in the past */
    private ConformanceCheckItem checkVc04Exp(ParsedToken token) {
        final String id   = "VC-04";
        final String name = "exp not expired";

        if (token.parseError() != null) {
            return ConformanceCheckItem.fail(id, name, "Token could not be parsed: " + token.parseError());
        }
        JsonNode expNode = token.payload() != null ? token.payload().get("exp") : null;
        if (expNode == null) {
            return ConformanceCheckItem.fail(id, name, "exp claim missing");
        }
        long expEpoch = expNode.asLong();
        if (Instant.ofEpochSecond(expEpoch).isAfter(Instant.now())) {
            return ConformanceCheckItem.pass(id, name);
        }
        return ConformanceCheckItem.fail(id, name,
            "token expired at " + Instant.ofEpochSecond(expEpoch));
    }

    /** VC-05: _sd_alg must equal sha-256 (SD-JWT tokens only) */
    private ConformanceCheckItem checkVc05SdAlg(ParsedToken token, boolean isSdJwt) {
        final String id   = "VC-05";
        final String name = "sd_alg is sha-256 (SD-JWT only)";

        if (!isSdJwt) {
            // Not applicable for plain JWT — treat as pass
            return ConformanceCheckItem.pass(id, name);
        }
        if (token.parseError() != null) {
            return ConformanceCheckItem.fail(id, name, "Token could not be parsed: " + token.parseError());
        }
        JsonNode sdAlg = token.payload() != null ? token.payload().get("_sd_alg") : null;
        if (sdAlg == null) {
            return ConformanceCheckItem.fail(id, name, "_sd_alg claim missing");
        }
        if ("sha-256".equals(sdAlg.asText())) {
            return ConformanceCheckItem.pass(id, name);
        }
        return ConformanceCheckItem.fail(id, name,
            "_sd_alg=" + sdAlg.asText() + " — expected sha-256");
    }

    // ── JWT parsing ────────────────────────────────────────────────────────────

    /**
     * Attempts Nimbus-based parse first, falls back to raw Base64 decode when
     * the token has an unusual structure (e.g. unsigned test vectors).
     */
    private ParsedToken parse(String jwtPart) {
        // 1 — Nimbus path (handles standard signed JWTs)
        try {
            SignedJWT jwt = SignedJWT.parse(jwtPart);
            JWSHeader header = jwt.getHeader();
            String alg = header.getAlgorithm() != null ? header.getAlgorithm().getName() : null;
            String rawPayload = jwt.getPayload().toString();
            JsonNode payloadNode = objectMapper.readTree(rawPayload);
            return new ParsedToken(alg, payloadNode, null);
        } catch (ParseException | java.io.IOException ignored) {
            // Fall through to raw decode
        }

        // 2 — Raw Base64url decode (unsigned test tokens, malformed headers, etc.)
        try {
            String[] parts = jwtPart.split("\\.");
            if (parts.length < 2) {
                return new ParsedToken(null, null, "Token does not have at least two dot-separated parts");
            }
            JsonNode header  = decodeBase64Json(parts[0]);
            JsonNode payload = decodeBase64Json(parts[1]);

            String alg = header != null && header.has("alg") ? header.get("alg").asText() : null;
            return new ParsedToken(alg, payload, null);
        } catch (Exception ex) {
            return new ParsedToken(null, null, ex.getMessage());
        }
    }

    private JsonNode decodeBase64Json(String base64url) throws java.io.IOException {
        byte[] decoded = Base64.getUrlDecoder().decode(padBase64(base64url));
        return objectMapper.readTree(decoded);
    }

    private static String padBase64(String input) {
        int mod = input.length() % 4;
        return mod == 0 ? input : input + "=".repeat(4 - mod);
    }

    // ── Rate limiting ──────────────────────────────────────────────────────────

    private boolean acquireToken(String ip) {
        Bucket bucket = ipBuckets.computeIfAbsent(ip, this::newBucket);
        return bucket.tryConsume(1);
    }

    private Bucket newBucket(String ip) {
        Bandwidth limit = Bandwidth.classic(
            RATE_LIMIT_PER_MIN,
            Refill.greedy(RATE_LIMIT_PER_MIN, Duration.ofMinutes(1)));
        return Bucket.builder().addLimit(limit).build();
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            // Take only the first IP in the chain (closest client)
            return forwarded.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }

    // ── Inner types ────────────────────────────────────────────────────────────

    /**
     * Parsed representation of a JWT's header {@code alg} and payload node.
     *
     * <p>When parsing fails, {@code parseError} is non-null and the other fields
     * are {@code null}.
     */
    private record ParsedToken(String headerAlg, JsonNode payload, String parseError) {}
}
