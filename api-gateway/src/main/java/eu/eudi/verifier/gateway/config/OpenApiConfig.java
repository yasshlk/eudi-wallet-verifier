package eu.eudi.verifier.gateway.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI eudiVerifierOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("EUDI Verifier Endpoint")
                .version("0.0.1")
                .description("""
                    Verifier Endpoint for eIDAS 2.0 credential verification using OpenID4VP.

                    Supports SD-JWT VC and ISO 18013-5 mDoc credential formats.
                    Implements the EU Digital Identity Wallet Architecture Reference Framework (ARF).
                    B2B authentication via `X-API-Key` header.
                    """)
                .contact(new Contact()
                    .name("EUDI Verifier Team")
                    .email("api@eudi-verifier.eu"))
                .license(new License()
                    .name("Proprietary")
                    .url("https://eudi-verifier.eu/terms")))
            .servers(List.of(
                new Server().url("http://localhost:8080").description("Local development"),
                new Server().url("https://dev.verifier-backend.eudiw.dev").description("Development environment")))
            .addSecurityItem(new SecurityRequirement().addList("ApiKeyAuth"))
            .components(new Components()
                .addSecuritySchemes("ApiKeyAuth", new SecurityScheme()
                    .type(SecurityScheme.Type.APIKEY)
                    .in(SecurityScheme.In.HEADER)
                    .name("X-API-Key")
                    .description("API key issued per tenant. Prefix: `sk_live_` or `sk_test_`")));
    }
}
