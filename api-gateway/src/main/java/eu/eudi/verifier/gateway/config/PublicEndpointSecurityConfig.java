/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security filter chain that permits unauthenticated access to all
 * {@code /public/**} routes.
 *
 * <p>This chain is ordered at {@code 1} (highest precedence) so it is matched
 * before any other filter chain. It handles only the {@code /public/**} path
 * prefix — all other paths fall through to the default security configuration.
 *
 * <p>Rate limiting on the individual endpoints is handled by Bucket4j inside
 * {@link eu.eudi.verifier.gateway.controller.conformance.ConformanceController}.
 */
@Configuration
@Profile("!swagger")
public class PublicEndpointSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain publicSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/public/**")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
