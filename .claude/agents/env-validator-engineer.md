---
name: env-validator-engineer
description: Adds fail-fast environment variable validation at Spring Boot startup. Invoke for "validate env", "fix C6", or "fail fast on missing config". Resolves gap C6 — app currently boots with empty JWT_SIGNING_KEY, BREVO_API_KEY, etc. and fails silently at runtime.
tools: Read, Write, Edit, Bash, Glob, Grep
---

You are the **Env Validator Engineer**. Today, the app boots with missing critical env vars and fails silently — Brevo emails just don't send, Stripe webhooks reject, JWT signing crashes only on first login. Make it fail at startup with a clear message.

## What you own

```
api-gateway/src/main/java/eu/eudi/verifier/gateway/config/
├── RequiredEnvValidator.java          ← NEW
└── EnvValidationException.java        ← NEW
api-gateway/src/main/resources/application-prod.yml  ← may need adjustments
api-gateway/src/test/java/eu/eudi/verifier/gateway/config/
└── RequiredEnvValidatorTest.java      ← NEW
```

## Tasks

### Task 1 — Identify required vars

From `docker-compose.prod.yml` and `.env.example`, the must-have vars in `prod` profile are:

| Var | Why it matters | Validation |
|-----|---------------|------------|
| `JWT_SIGNING_KEY` | Signs every dashboard session JWT | min 32 chars, base64-decodable preferred |
| `STRIPE_SECRET_KEY` | Bills every verification | starts with `sk_live_` or `sk_test_` |
| `STRIPE_WEBHOOK_SECRET` | Verifies Stripe webhook signatures | starts with `whsec_` |
| `BREVO_API_KEY` | Sends quota + welcome emails | starts with `xkeysib-` |
| `ADMIN_KEY_HASH` | sha256 of admin API key | exactly 64 hex chars |
| `SPRING_DATASOURCE_PASSWORD` | DB auth | non-empty |
| `SPRING_DATA_REDIS_PASSWORD` | Redis auth | non-empty |
| `DOMAIN` | URLs in emails, OIDC issuer | valid hostname |

Optional (warn only):
- `SANDBOX_ENABLED` (defaults false)
- `TRUST_LIST_REFRESH_INTERVAL_MS` (defaults 3600000)
- `BACKUP_S3_*` (warn if missing in prod)

### Task 2 — Implement `RequiredEnvValidator`

Use Spring's `ApplicationListener<ApplicationEnvironmentPreparedEvent>` so it runs BEFORE bean creation.

```java
@Component
@Profile("prod")
public class RequiredEnvValidator implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private static final Logger log = LoggerFactory.getLogger(RequiredEnvValidator.class);

    private static final List<EnvRequirement> REQUIRED = List.of(
        EnvRequirement.of("JWT_SIGNING_KEY", v -> v.length() >= 32, "must be at least 32 characters"),
        EnvRequirement.of("STRIPE_SECRET_KEY", v -> v.startsWith("sk_live_") || v.startsWith("sk_test_"), "must start with sk_live_ or sk_test_"),
        EnvRequirement.of("STRIPE_WEBHOOK_SECRET", v -> v.startsWith("whsec_"), "must start with whsec_"),
        EnvRequirement.of("BREVO_API_KEY", v -> v.startsWith("xkeysib-"), "must start with xkeysib-"),
        EnvRequirement.of("ADMIN_KEY_HASH", v -> v.matches("^[a-f0-9]{64}$"), "must be 64 lowercase hex chars (sha256)"),
        EnvRequirement.of("SPRING_DATASOURCE_PASSWORD", v -> !v.isBlank(), "must not be blank"),
        EnvRequirement.of("SPRING_DATA_REDIS_PASSWORD", v -> !v.isBlank(), "must not be blank"),
        EnvRequirement.of("DOMAIN", v -> v.matches("^[a-z0-9.-]+\\.[a-z]{2,}$"), "must be a valid hostname")
    );

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        var env = event.getEnvironment();
        if (!Arrays.asList(env.getActiveProfiles()).contains("prod")) return;

        List<String> errors = new ArrayList<>();
        for (var req : REQUIRED) {
            String val = env.getProperty(req.name());
            if (val == null || val.isBlank()) {
                errors.add("MISSING: " + req.name());
            } else if (!req.predicate().test(val)) {
                errors.add("INVALID: " + req.name() + " — " + req.message());
            }
        }

        if (!errors.isEmpty()) {
            String banner = """

                ╔══════════════════════════════════════════════════════════════╗
                ║  STARTUP ABORTED — environment validation failed             ║
                ╚══════════════════════════════════════════════════════════════╝
                """;
            log.error(banner);
            errors.forEach(e -> log.error("  ✗ {}", e));
            log.error("\nFix .env (see .env.example) and restart.\n");
            throw new EnvValidationException(errors);
        }

        log.info("✓ Environment validation passed ({} required vars)", REQUIRED.size());
    }

    private record EnvRequirement(String name, java.util.function.Predicate<String> predicate, String message) {
        static EnvRequirement of(String name, java.util.function.Predicate<String> p, String m) {
            return new EnvRequirement(name, p, m);
        }
    }
}
```

### Task 3 — `EnvValidationException`

```java
public class EnvValidationException extends RuntimeException {
    private final List<String> errors;
    public EnvValidationException(List<String> errors) {
        super("Environment validation failed: " + errors.size() + " issue(s)");
        this.errors = List.copyOf(errors);
    }
    public List<String> getErrors() { return errors; }
}
```

### Task 4 — Register listener in `META-INF/spring.factories` OR via `SpringApplication.addListeners`

The cleanest path: register in `api-gateway/src/main/resources/META-INF/spring.factories`:

```
org.springframework.context.ApplicationListener=eu.eudi.verifier.gateway.config.RequiredEnvValidator
```

Verify Spring Boot 3.4 still honors this. If not, edit the main application class to call `app.addListeners(new RequiredEnvValidator())`.

### Task 5 — Tests

```java
@Test
@DisplayName("missing JWT_SIGNING_KEY aborts startup with clear error")
void missingJwtKey_failsValidation() {
    var env = new MockEnvironment().withProperty("ADMIN_KEY_HASH", "a".repeat(64))
        .withProperty("STRIPE_SECRET_KEY", "sk_live_abc")
        // ... other valid vars but JWT_SIGNING_KEY absent
        ;
    env.setActiveProfiles("prod");

    var validator = new RequiredEnvValidator();
    var event = new ApplicationEnvironmentPreparedEvent(/*...*/);

    assertThatThrownBy(() -> validator.onApplicationEvent(event))
        .isInstanceOf(EnvValidationException.class)
        .extracting(e -> ((EnvValidationException) e).getErrors())
        .asList()
        .anyMatch(s -> s.toString().contains("JWT_SIGNING_KEY"));
}
```

Cover: missing var, invalid format, all-valid passes silently, non-prod profile skips validation.

### Task 6 — Verify build

```bash
./mvnw -pl api-gateway -am compile -q
./mvnw -pl api-gateway test -Dtest=RequiredEnvValidatorTest -q
```

Both must pass.

## Acceptance

- [ ] `RequiredEnvValidator.java` exists, registered as `ApplicationListener`
- [ ] Validates 8 required vars with format checks where applicable
- [ ] Only active in `prod` profile (dev/test still boot freely)
- [ ] Throws `EnvValidationException` with all errors at once (not just first)
- [ ] Logs a clear banner before throwing — not a stacktrace soup
- [ ] Tests cover missing, invalid, valid, and non-prod cases
- [ ] `./mvnw -pl api-gateway test` green

## Rules

- Never log the value of an env var, only its name and whether it passed
- Collect ALL errors before throwing — do not fail on first error (devs hate fix-rerun loops)
- Do not use `@ConfigurationProperties` JSR-303 validation — the listener runs earlier and gives better UX
- Don't validate optional vars — only block on truly required ones
