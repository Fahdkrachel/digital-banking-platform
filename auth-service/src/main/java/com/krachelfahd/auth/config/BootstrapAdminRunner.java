package com.krachelfahd.auth.config;

import com.krachelfahd.auth.model.AppRole;
import com.krachelfahd.auth.model.AppUser;
import com.krachelfahd.auth.repository.AppUserRepository;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {
    private final Environment environment;
    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    public BootstrapAdminRunner(Environment environment, AppUserRepository users, PasswordEncoder passwords) {
        this.environment = environment; this.users = users; this.passwords = passwords;
    }
    @Override
    public void run(ApplicationArguments args) {
        String email = environment.getProperty("AUTH_BOOTSTRAP_ADMIN_EMAIL");
        String password = environment.getProperty("AUTH_BOOTSTRAP_ADMIN_PASSWORD");
        if (email == null || email.isBlank() || password == null || password.length() < 12) return;
        if (!users.existsByEmailIgnoreCase(email))
            users.save(new AppUser(email, passwords.encode(password), Set.of(AppRole.ADMIN)));
    }
}
