package com.krachelfahd.auth.service;

import com.krachelfahd.auth.model.AppRole;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final String issuer;
    private final long lifetimeMinutes;

    public JwtTokenService(JwtEncoder encoder,
            @Value("${security.jwt.issuer:kbank-auth}") String issuer,
            @Value("${security.jwt.lifetime-minutes:60}") long lifetimeMinutes) {
        this.encoder = encoder;
        this.issuer = issuer;
        this.lifetimeMinutes = lifetimeMinutes;
    }

    public Token issue(String email, java.util.Set<AppRole> roles) {
        Instant now = Instant.now();
        Instant expires = now.plus(lifetimeMinutes, ChronoUnit.MINUTES);
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(email).issuedAt(now).expiresAt(expires)
            .claim("roles", roles.stream().map(Enum::name).sorted().toList()).build();
        String value = encoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims)).getTokenValue();
        return new Token(value, "Bearer", expires, roles);
    }

    public Token issueService(String clientId) {
        return issue("service:" + clientId, java.util.Set.of(AppRole.SERVICE));
    }

    public record Token(String accessToken, String tokenType, Instant expiresAt, java.util.Set<AppRole> roles) {}
}
