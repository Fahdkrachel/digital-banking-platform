package com.krachelfahd.account.config;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@io.swagger.v3.oas.annotations.security.SecurityScheme(name = "bearerAuth", type = io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@Configuration
@EnableMethodSecurity
public class ApiSecurityConfiguration {
    @Bean SecretKey jwtSecretKey(@Value("${security.jwt.secret-base64}") String encoded) {
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length < 32) throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
    @Bean JwtDecoder jwtDecoder(SecretKey key, @Value("${security.jwt.issuer:kbank-auth}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }
    @Bean JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> authorities(jwt));
        return converter;
    }
    private static java.util.Collection<org.springframework.security.core.GrantedAuthority> authorities(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        if (roles == null) return java.util.List.of();
        return roles.stream().<org.springframework.security.core.GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
    }
    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter converter) throws Exception {
        return http.csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health").permitAll()
                .requestMatchers("/api/movements/**").hasAnyRole("SERVICE", "OPERATIONS", "ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/customers", "/api/accounts").hasAnyRole("CONSEILLER", "ADMIN", "SERVICE")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/accounts/*/limits").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN", "SERVICE")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/accounts/*/close", "/api/accounts/*/card").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN", "SERVICE")
                .requestMatchers("/api/accounts/**", "/api/customers/**").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN", "SERVICE")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
            .build();
    }
}
