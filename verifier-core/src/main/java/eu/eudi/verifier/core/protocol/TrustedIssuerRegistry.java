package eu.eudi.verifier.core.protocol;

/**
 * Port for checking whether a credential issuer is on the EU Trusted List.
 * Implemented by the Caffeine-backed cache in the cache package.
 */
public interface TrustedIssuerRegistry {
    boolean isTrusted(String issuerDid);
    boolean isWalletCertified(String walletAttestation);

    /**
     * Load trusted issuers from the given Trust List URL.
     * Returns the number of issuers loaded.
     * Implementations must keep stale cache on fetch failure (fail-open).
     */
    int loadFrom(java.net.URL trustListUrl);
}
