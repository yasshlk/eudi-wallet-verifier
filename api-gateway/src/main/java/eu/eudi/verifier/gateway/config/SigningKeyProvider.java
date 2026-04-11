package eu.eudi.verifier.gateway.config;

import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;

/**
 * Provides the EC signing key used to sign JAR (JWT Authorization Request) tokens.
 *
 * <p>Strategy:
 * <ol>
 *   <li>Try to read the PEM file at {@code eudi.verifier.signing-key-path}.</li>
 *   <li>If the file does not exist (dev environment), generate an ephemeral EC key
 *       and log a WARNING so engineers know it is not production-safe.</li>
 * </ol>
 */
@Component
public class SigningKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(SigningKeyProvider.class);

    private final ECKey signingKey;

    public SigningKeyProvider(VerifierProperties properties) {
        this.signingKey = loadOrGenerate(properties.signingKeyPath());
    }

    public ECKey getSigningKey() {
        return signingKey;
    }

    private ECKey loadOrGenerate(String keyPath) {
        if (keyPath != null && !keyPath.isBlank()) {
            Path path = Path.of(keyPath);
            if (Files.exists(path)) {
                return loadFromFile(path);
            }
            log.warn(
                "Signing key file not found at '{}' — generating ephemeral EC key for dev. "
                    + "Set VERIFIER_SIGNING_KEY_PATH to a real P-256 key in production.",
                keyPath);
        } else {
            log.warn(
                "eudi.verifier.signing-key-path is not configured — "
                    + "generating ephemeral EC key. NOT suitable for production.");
        }
        return generateEphemeralKey();
    }

    private ECKey loadFromFile(Path path) {
        try {
            String pem = Files.readString(path);
            ECKey key = ECKey.parseFromPEMEncodedObjects(pem).toECKey();
            log.info("Loaded EC signing key from {}", path);
            return key;
        } catch (IOException | com.nimbusds.jose.JOSEException e) {
            log.error("Failed to load signing key from '{}': {} — falling back to ephemeral key",
                path, e.getMessage());
            return generateEphemeralKey();
        }
    }

    private ECKey generateEphemeralKey() {
        try {
            ECKey key = new ECKeyGenerator(Curve.P_256).generate();
            log.warn("Generated ephemeral EC signing key — JWTs will not be verifiable across restarts");
            return key;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot generate ephemeral EC key", e);
        }
    }
}
