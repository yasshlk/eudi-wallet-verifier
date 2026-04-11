package eu.eudi.verifier.gateway.service;

/**
 * Thrown when a wallet callback targets a session that has passed its expiry time.
 * Maps to HTTP 410 Gone.
 */
public class SessionExpiredException extends RuntimeException {
    public SessionExpiredException(String message) {
        super(message);
    }
}
