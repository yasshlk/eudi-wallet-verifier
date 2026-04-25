package eu.eudi.verifier.gateway.config;

import java.util.List;

public class EnvValidationException extends RuntimeException {

    private final List<String> errors;

    public EnvValidationException(List<String> errors) {
        super("Environment validation failed with " + errors.size() + " issue(s):\n" +
              String.join("\n", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> getErrors() {
        return errors;
    }
}
