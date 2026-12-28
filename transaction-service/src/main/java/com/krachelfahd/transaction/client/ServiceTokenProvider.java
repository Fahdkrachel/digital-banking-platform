package com.krachelfahd.transaction.client;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ServiceTokenProvider {
    private final RestClient auth;
    private final String clientId;
    private final String clientSecret;
    private volatile CachedToken cached;

    public ServiceTokenProvider(@Value("${clients.auth.url}") String authUrl,
            @Value("${security.service.client-id}") String clientId,
            @Value("${security.service.client-secret}") String clientSecret) {
        this.auth = RestClient.create(authUrl);
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String token() {
        CachedToken current = cached;
        if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(30))) return current.value();
        synchronized (this) {
            current = cached;
            if (current == null || !current.expiresAt().isAfter(Instant.now().plusSeconds(30))) {
                TokenResponse response = auth.post().uri("/api/auth/service-token")
                    .body(new ServiceCredentials(clientId, clientSecret)).retrieve().body(TokenResponse.class);
                if (response == null || response.accessToken() == null || response.expiresAt() == null)
                    throw new IllegalStateException("Auth Service n'a pas fourni de jeton technique");
                current = new CachedToken(response.accessToken(), response.expiresAt());
                cached = current;
            }
            return current.value();
        }
    }

    private record ServiceCredentials(String clientId, String clientSecret) {}
    private record TokenResponse(String accessToken, Instant expiresAt) {}
    private record CachedToken(String value, Instant expiresAt) {}
}
