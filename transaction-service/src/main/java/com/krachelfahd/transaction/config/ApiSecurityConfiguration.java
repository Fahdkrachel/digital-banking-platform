package com.krachelfahd.transaction.config;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
public class ApiSecurityConfiguration {
    @Bean SecretKey jwtSecretKey(@Value("${security.jwt.secret-base64}") String encoded) {
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length < 32) throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
    @Bean JwtDecoder jwtDecoder(SecretKey key, @Value("${security.jwt.issuer:kbank-auth}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build(); decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer)); return decoder;
    }
    @Bean JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(jwt -> { var roles = jwt.getClaimAsStringList("roles"); return roles == null ? java.util.List.<org.springframework.security.core.GrantedAuthority>of() : roles.stream().<org.springframework.security.core.GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList(); }); return c;
    }
    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter c) throws Exception {
        return http.csrf(csrf -> csrf.disable()).authorizeHttpRequests(auth -> auth
            .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health").permitAll()
            .requestMatchers("/api/audit/**").hasAnyRole("AUDITEUR", "ADMIN", "SERVICE")
            .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/complaints/*/review", "/api/complaints/*/accept", "/api/complaints/*/reject").hasAnyRole("RECLAMATIONS", "ADMIN", "SERVICE")
            .requestMatchers("/api/complaints/**").hasAnyRole("CLIENT", "RECLAMATIONS", "ADMIN", "SERVICE")
            .requestMatchers("/api/transactions/*/complete", "/api/transactions/*/fail", "/api/transactions/*/cancel", "/api/transactions/*/reverse").hasAnyRole("OPERATIONS", "ADMIN", "SERVICE")
            .requestMatchers("/api/transactions/**").hasAnyRole("CLIENT", "CONSEILLER", "OPERATIONS", "ADMIN", "SERVICE")
            .anyRequest().authenticated()).oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(c))).build();
    }
}
