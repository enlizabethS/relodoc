package com.relodoc.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;

@Validated
@ConfigurationProperties("app.bootstrap-admin")
public record BootstrapAdminProperties(
        boolean enabled, @Email @Size(max = 254) String email, String password) {
    @AssertTrue(
            message =
                    "Enabled administrator bootstrap requires a valid email and a 12-72 byte"
                            + " password")
    public boolean isConfigurationValid() {
        return !enabled
                || (email != null
                        && email.length() <= 254
                        && email.matches("[^@]+@[^@]+[.][^@]+")
                        && email.chars().noneMatch(Character::isWhitespace)
                        && password != null
                        && !password.isBlank()
                        && password.length() >= 12
                        && password.getBytes(StandardCharsets.UTF_8).length <= 72);
    }

    @Override
    public String toString() {
        return "BootstrapAdminProperties[enabled=" + enabled + ", password=REDACTED]";
    }
}
