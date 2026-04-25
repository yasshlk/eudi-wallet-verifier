package eu.eudi.verifier.gateway.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class RequiredEnvValidatorTest {

    private final RequiredEnvValidator validator = new RequiredEnvValidator();
    private final SpringApplication app = new SpringApplication();

    private StandardEnvironment validProdEnv() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "JWT_SIGNING_KEY",              "a".repeat(32),
            "STRIPE_SECRET_KEY",            "sk_test_abc123",
            "STRIPE_WEBHOOK_SECRET",        "whsec_abc123",
            "BREVO_API_KEY",                "xkeysib-abc123",
            "ADMIN_KEY_HASH",               "a".repeat(64),
            "SPRING_DATASOURCE_PASSWORD",   "secret",
            "SPRING_DATA_REDIS_PASSWORD",   "secret"
        )));
        return env;
    }

    @Test
    @DisplayName("valid prod env passes without error")
    void allValid_passes() {
        var env = validProdEnv();
        assertThatNoException().isThrownBy(() -> validator.postProcessEnvironment(env, app));
    }

    @Test
    @DisplayName("non-prod profile skips validation entirely")
    void nonProd_skipsValidation() {
        var env = new StandardEnvironment(); // nothing set, no prod profile
        env.setActiveProfiles("dev");
        assertThatNoException().isThrownBy(() -> validator.postProcessEnvironment(env, app));
    }

    @Test
    @DisplayName("no active profiles skips validation")
    void noProfile_skipsValidation() {
        var env = new StandardEnvironment(); // default profiles only
        assertThatNoException().isThrownBy(() -> validator.postProcessEnvironment(env, app));
    }

    @Test
    @DisplayName("missing JWT_SIGNING_KEY aborts with MISSING error")
    void missingJwtKey_fails() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "STRIPE_SECRET_KEY",          "sk_test_abc123",
            "STRIPE_WEBHOOK_SECRET",      "whsec_abc123",
            "BREVO_API_KEY",              "xkeysib-abc123",
            "ADMIN_KEY_HASH",             "a".repeat(64),
            "SPRING_DATASOURCE_PASSWORD", "secret",
            "SPRING_DATA_REDIS_PASSWORD", "secret"
        )));

        assertThatThrownBy(() -> validator.postProcessEnvironment(env, app))
            .isInstanceOf(EnvValidationException.class)
            .satisfies(ex -> assertThat(((EnvValidationException) ex).getErrors())
                .anyMatch(e -> e.contains("JWT_SIGNING_KEY") && e.contains("MISSING")));
    }

    @Test
    @DisplayName("JWT_SIGNING_KEY shorter than 32 chars reports INVALID")
    void shortJwtKey_fails() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "JWT_SIGNING_KEY",              "tooshort",
            "STRIPE_SECRET_KEY",            "sk_test_abc123",
            "STRIPE_WEBHOOK_SECRET",        "whsec_abc123",
            "BREVO_API_KEY",                "xkeysib-abc123",
            "ADMIN_KEY_HASH",               "a".repeat(64),
            "SPRING_DATASOURCE_PASSWORD",   "secret",
            "SPRING_DATA_REDIS_PASSWORD",   "secret"
        )));

        assertThatThrownBy(() -> validator.postProcessEnvironment(env, app))
            .isInstanceOf(EnvValidationException.class)
            .satisfies(ex -> assertThat(((EnvValidationException) ex).getErrors())
                .anyMatch(e -> e.contains("JWT_SIGNING_KEY") && e.contains("INVALID")));
    }

    @Test
    @DisplayName("invalid STRIPE_SECRET_KEY reports INVALID with hint")
    void invalidStripeKey_fails() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "JWT_SIGNING_KEY",              "a".repeat(32),
            "STRIPE_SECRET_KEY",            "pk_live_wrong",  // publishable key, not secret
            "STRIPE_WEBHOOK_SECRET",        "whsec_abc123",
            "BREVO_API_KEY",                "xkeysib-abc123",
            "ADMIN_KEY_HASH",               "a".repeat(64),
            "SPRING_DATASOURCE_PASSWORD",   "secret",
            "SPRING_DATA_REDIS_PASSWORD",   "secret"
        )));

        assertThatThrownBy(() -> validator.postProcessEnvironment(env, app))
            .isInstanceOf(EnvValidationException.class)
            .satisfies(ex -> assertThat(((EnvValidationException) ex).getErrors())
                .anyMatch(e -> e.contains("STRIPE_SECRET_KEY") && e.contains("INVALID")));
    }

    @Test
    @DisplayName("collects ALL errors before throwing, not just first")
    void collectsAllErrors() {
        var env = new StandardEnvironment(); // no props at all
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> validator.postProcessEnvironment(env, app))
            .isInstanceOf(EnvValidationException.class)
            .satisfies(ex -> assertThat(((EnvValidationException) ex).getErrors())
                .hasSizeGreaterThanOrEqualTo(7)); // all 7 rules fail
    }

    @Test
    @DisplayName("invalid ADMIN_KEY_HASH (wrong length) reports INVALID")
    void invalidAdminKeyHash_fails() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "JWT_SIGNING_KEY",              "a".repeat(32),
            "STRIPE_SECRET_KEY",            "sk_test_abc123",
            "STRIPE_WEBHOOK_SECRET",        "whsec_abc123",
            "BREVO_API_KEY",                "xkeysib-abc123",
            "ADMIN_KEY_HASH",               "placeholder_sha256_hex",  // not 64 hex chars
            "SPRING_DATASOURCE_PASSWORD",   "secret",
            "SPRING_DATA_REDIS_PASSWORD",   "secret"
        )));

        assertThatThrownBy(() -> validator.postProcessEnvironment(env, app))
            .isInstanceOf(EnvValidationException.class)
            .satisfies(ex -> assertThat(((EnvValidationException) ex).getErrors())
                .anyMatch(e -> e.contains("ADMIN_KEY_HASH") && e.contains("INVALID")));
    }

    @Test
    @DisplayName("EnvValidationException message includes all error lines")
    void exceptionMessageContainsAllErrors() {
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod");

        var ex = catchThrowableOfType(
            () -> validator.postProcessEnvironment(env, app),
            EnvValidationException.class
        );

        assertThat(ex).isNotNull();
        assertThat(ex.getErrors()).hasSizeGreaterThanOrEqualTo(7);
        // getMessage() should contain error count
        assertThat(ex.getMessage()).contains("7");
    }
}
