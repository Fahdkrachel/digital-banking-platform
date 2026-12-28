package com.krachelfahd.auth.service;

import com.krachelfahd.auth.model.AppRole;
import com.krachelfahd.auth.model.AppUser;
import com.krachelfahd.auth.repository.AppUserRepository;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authentication;
    private final JwtTokenService tokens;
    private final String serviceClientId;
    private final String serviceClientSecret;

    public AuthService(AppUserRepository users, PasswordEncoder passwords,
                       AuthenticationManager authentication, JwtTokenService tokens,
                       @Value("${security.service.client-id:}") String serviceClientId,
                       @Value("${security.service.client-secret:}") String serviceClientSecret) {
        this.users = users; this.passwords = passwords; this.authentication = authentication; this.tokens = tokens;
        this.serviceClientId = serviceClientId; this.serviceClientSecret = serviceClientSecret;
    }

    @Transactional
    public UserView registerClient(String email, String password) {
        return createUser(email, password, Set.of(AppRole.CLIENT));
    }

    @Transactional
    public UserView createUser(String email, String password, Set<AppRole> roles) {
        String normalizedEmail = email.toLowerCase().trim();
        if (users.existsByEmailIgnoreCase(normalizedEmail)) throw new EmailAlreadyUsedException();
        if (roles == null || roles.isEmpty() || roles.contains(AppRole.SERVICE))
            throw new IllegalArgumentException("Rôles utilisateur invalides");
        AppUser saved = users.save(new AppUser(normalizedEmail, passwords.encode(password), roles));
        return new UserView(saved.getEmail(), saved.getRoles());
    }

    public JwtTokenService.Token login(String email, String password) {
        String normalizedEmail = email.toLowerCase().trim();
        authentication.authenticate(new UsernamePasswordAuthenticationToken(normalizedEmail, password));
        AppUser user = users.findByEmailIgnoreCase(normalizedEmail).orElseThrow();
        return tokens.issue(user.getEmail(), user.getRoles());
    }

    public JwtTokenService.Token serviceToken(String clientId, String clientSecret) {
        if (serviceClientId.isBlank() || serviceClientSecret.isBlank()
                || !MessageDigest.isEqual(serviceClientId.getBytes(StandardCharsets.UTF_8), clientId.getBytes(StandardCharsets.UTF_8))
                || !MessageDigest.isEqual(serviceClientSecret.getBytes(StandardCharsets.UTF_8), clientSecret.getBytes(StandardCharsets.UTF_8)))
            throw new org.springframework.security.authentication.BadCredentialsException("Identifiants de service invalides");
        return tokens.issueService(clientId);
    }

    public record UserView(String email, Set<AppRole> roles) {}
    public static class EmailAlreadyUsedException extends RuntimeException {
        public EmailAlreadyUsedException() { super("Cette adresse e-mail est déjà utilisée"); }
    }
}
