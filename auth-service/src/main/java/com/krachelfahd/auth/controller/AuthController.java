package com.krachelfahd.auth.controller;

import com.krachelfahd.auth.model.AppRole;
import com.krachelfahd.auth.service.AuthService;
import com.krachelfahd.auth.service.JwtTokenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthService.UserView register(@Valid @RequestBody Credentials request) {
        return auth.registerClient(request.email(), request.password());
    }

    @PostMapping("/login")
    public JwtTokenService.Token login(@Valid @RequestBody Credentials request) {
        return auth.login(request.email(), request.password());
    }

    @PostMapping("/service-token")
    public JwtTokenService.Token serviceToken(@Valid @RequestBody ServiceCredentials request) {
        return auth.serviceToken(request.clientId(), request.clientSecret());
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    public AuthService.UserView createStaff(@Valid @RequestBody CreateUser request) {
        return auth.createUser(request.email(), request.password(), request.roles());
    }

    public record Credentials(@NotBlank @Email String email,
                              @NotBlank @Size(min = 12, max = 100) String password) {}
    public record CreateUser(@NotBlank @Email String email,
                             @NotBlank @Size(min = 12, max = 100) String password,
                             @NotEmpty Set<AppRole> roles) {}
    public record ServiceCredentials(@NotBlank String clientId, @NotBlank String clientSecret) {}
}
