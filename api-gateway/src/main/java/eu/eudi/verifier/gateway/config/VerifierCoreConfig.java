package eu.eudi.verifier.gateway.config;

import eu.eudi.verifier.core.cache.CaffeineTrustedIssuerRegistry;
import eu.eudi.verifier.core.credential.MdocVpHandler;
import eu.eudi.verifier.core.credential.SdJwtVpHandler;
import eu.eudi.verifier.core.protocol.TrustedIssuerRegistry;
import eu.eudi.verifier.core.protocol.VpTokenDispatcher;
import eu.eudi.verifier.core.protocol.VpTokenHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Wires verifier-core classes (plain Java, no Spring annotations) as Spring beans.
 */
@Configuration
public class VerifierCoreConfig {

    @Bean
    public TrustedIssuerRegistry trustedIssuerRegistry() {
        return new CaffeineTrustedIssuerRegistry(
            issuerDid -> true,   // default loader — replaced by TrustListConfig at startup
            wallet -> true       // default loader — fail-open for wallet certification
        );
    }

    @Bean
    public VpTokenHandler<?> sdJwtVpHandler(SigningKeyProvider signingKeyProvider) {
        // SD-JWT verification uses the same EC key family; provide the public key
        return new SdJwtVpHandler(signingKeyProvider.getSigningKey().toPublicJWK());
    }

    @Bean
    public VpTokenHandler<?> mdocVpHandler() {
        return new MdocVpHandler();
    }

    @Bean
    public VpTokenDispatcher vpTokenDispatcher(
            List<VpTokenHandler<?>> handlers,
            TrustedIssuerRegistry trustedIssuerRegistry) {
        return new VpTokenDispatcher(handlers, trustedIssuerRegistry);
    }
}
