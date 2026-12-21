package com.relodoc.auth;

import com.relodoc.user.User;
import com.relodoc.user.UserRepository;
import com.relodoc.user.UserRole;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
@ConditionalOnProperty(prefix = "app.bootstrap-admin", name = "enabled", havingValue = "true")
public class AdminBootstrap implements ApplicationRunner {
    private final BootstrapAdminProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwords;

    public AdminBootstrap(
            BootstrapAdminProperties properties, UserRepository users, PasswordEncoder passwords) {
        this.properties = properties;
        this.users = users;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        String email = properties.email().strip().toLowerCase(Locale.ROOT);
        User existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            if (existing.getRole() != UserRole.ADMIN || !existing.isEnabled()) {
                throw new IllegalStateException(
                        "Bootstrap cannot elevate or re-enable an existing account");
            }
            return;
        }
        users.saveAndFlush(
                new User(
                        email,
                        passwords.encode(properties.password()),
                        "Administrator",
                        UserRole.ADMIN));
    }
}
