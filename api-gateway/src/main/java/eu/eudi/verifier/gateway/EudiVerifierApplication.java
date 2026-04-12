package eu.eudi.verifier.gateway;

import eu.eudi.verifier.gateway.config.VerifierProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@EnableAspectJAutoProxy
@EnableConfigurationProperties(VerifierProperties.class)
public class EudiVerifierApplication {
    public static void main(String[] args) {
        SpringApplication.run(EudiVerifierApplication.class, args);
    }
}
