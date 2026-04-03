package eu.eudi.verifier.core.protocol;

public class VpTokenParseException extends Exception {
    public VpTokenParseException(String message) {
        super(message);
    }
    public VpTokenParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
