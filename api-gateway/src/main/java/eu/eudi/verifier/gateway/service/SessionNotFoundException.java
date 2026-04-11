package eu.eudi.verifier.gateway.service;

/**
 * Thrown when a transaction/session ID cannot be found in the database.
 * Maps to HTTP 404 Not Found.
 */
public class SessionNotFoundException extends RuntimeException {
    public SessionNotFoundException(String message) {
        super(message);
    }
}
