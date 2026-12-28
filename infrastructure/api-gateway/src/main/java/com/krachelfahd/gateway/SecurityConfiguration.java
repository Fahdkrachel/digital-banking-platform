package com.krachelfahd.gateway;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

@io.swagger.v3.oas.annotations.security.SecurityScheme(name = "bearerAuth", type = io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@Configuration
public class SecurityConfiguration {
    @Bean
    SecretKey jwtSecretKey(@Value("${security.jwt.secret-base64}") String encodedSecret) {
        byte[] secret = Base64.getDecoder().decode(encodedSecret);
        if (secret.length < 32) throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder(SecretKey key, @Value("${security.jwt.issuer:kbank-auth}") String issuer) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withSecretKey(key).build();
        OAuth2TokenValidator<Jwt> validator = JwtValidators.createDefaultWithIssuer(issuer);
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            var roles = jwt.getClaimAsStringList("roles");
            if (roles == null) return java.util.List.<GrantedAuthority>of();
            return roles.stream().<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        });
        var reactiveConverter = new ReactiveJwtAuthenticationConverterAdapter(converter);

        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(auth -> auth
                .pathMatchers("/api/auth/register", "/api/auth/login", "/api/auth/service-token", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health").permitAll()
                .pathMatchers("/api/audit/**").hasAnyRole("AUDITEUR", "ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/complaints/*/review", "/api/complaints/*/accept", "/api/complaints/*/reject")
                    .hasAnyRole("RECLAMATIONS", "ADMIN")
                .pathMatchers("/api/complaints/**").hasAnyRole("CLIENT", "RECLAMATIONS", "ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/transactions/*/complete", "/api/transactions/*/fail",
                    "/api/transactions/*/cancel", "/api/transactions/*/reverse")
                    .hasAnyRole("OPERATIONS", "ADMIN")
                .pathMatchers("/api/transactions/**").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN")
                .pathMatchers("/api/risks/**").hasAnyRole("ANTIFRAUDE", "OPERATIONS", "ADMIN")
                .pathMatchers("/api/movements/**").hasAnyRole("OPERATIONS", "ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/customers", "/api/accounts").hasAnyRole("CONSEILLER", "ADMIN")
                .pathMatchers(HttpMethod.PATCH, "/api/accounts/*/limits").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/accounts/*/close", "/api/accounts/*/card").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN")
                .pathMatchers("/api/accounts/**", "/api/customers/**")
                    .hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/notifications").hasAnyRole("OPERATIONS", "ADMIN")
                .pathMatchers("/api/notifications/**").hasAnyRole("CLIENT", "OPERATIONS", "ADMIN")
                .pathMatchers("/api/fees/**", "/api/fx/**", "/api/rag/**", "/mcp/**").authenticated()
                .anyExchange().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(reactiveConverter)))
            .build();
    }
}
