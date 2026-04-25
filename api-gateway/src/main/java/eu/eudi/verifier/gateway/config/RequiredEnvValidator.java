package eu.eudi.verifier.gateway.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

public class RequiredEnvValidator implements EnvironmentPostProcessor {

    private record EnvRule(String name, Predicate<String> valid, String hint) {}

    private static final List<EnvRule> RULES = List.of(
        new EnvRule("JWT_SIGNING_KEY",
            v -> v.length() >= 32,
            "must be at least 32 characters"),
        new EnvRule("STRIPE_SECRET_KEY",
            v -> v.startsWith("sk_live_") || v.startsWith("sk_test_"),
            "must start with sk_live_ or sk_test_"),
        new EnvRule("STRIPE_WEBHOOK_SECRET",
            v -> v.startsWith("whsec_"),
            "must start with whsec_"),
        new EnvRule("BREVO_API_KEY",
            v -> v.startsWith("xkeysib-"),
            "must start with xkeysib-"),
        new EnvRule("ADMIN_KEY_HASH",
            v -> v.matches("^[a-f0-9]{64}$"),
            "must be exactly 64 lowercase hex characters (SHA-256)"),
        new EnvRule("SPRING_DATASOURCE_PASSWORD",
            v -> !v.isBlank(),
            "must not be blank"),
        new EnvRule("SPRING_DATA_REDIS_PASSWORD",
            v -> !v.isBlank(),
            "must not be blank")
    );

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment,
                                       SpringApplication application) {
        // Only enforce in prod profile
        boolean isProd = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        if (!isProd) return;

        List<String> errors = new ArrayList<>();

        for (EnvRule rule : RULES) {
            String value = environment.getProperty(rule.name());
            if (value == null || value.isBlank()) {
                errors.add("  MISSING  " + rule.name());
            } else if (!rule.valid().test(value)) {
                errors.add("  INVALID  " + rule.name() + " — " + rule.hint());
            }
        }

        if (!errors.isEmpty()) {
            String message = """

╔══════════════════════════════════════════════════════════════════╗
║  STARTUP ABORTED — environment validation failed (prod profile)  ║
╚══════════════════════════════════════════════════════════════════╝

""" + String.join("\n", errors) + """


Fix .env (see .env.example) then restart.
""";
            System.err.println(message);
            throw new EnvValidationException(errors);
        }
    }
}
