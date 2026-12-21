package com.relodoc.security;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.Base64;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotBlank String secretBase64,
        @NotBlank String issuer,
        @NotNull Duration accessTokenTtl,
        @NotNull Duration refreshTokenTtl) {
    @AssertTrue(message = "JWT key must be Base64 encoding of at least 64 random bytes")
    public boolean isKeyValid() {
        try {
            return secretBase64 != null && Base64.getDecoder().decode(secretBase64).length >= 64;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @AssertTrue(
            message =
                    "Access TTL must be 1-30 minutes; refresh TTL must be longer and at most 30"
                            + " days; use whole seconds")
    public boolean isLifetimeValid() {
        return accessTokenTtl != null
                && refreshTokenTtl != null
                && accessTokenTtl.compareTo(Duration.ofMinutes(1)) >= 0
                && accessTokenTtl.compareTo(Duration.ofMinutes(30)) <= 0
                && refreshTokenTtl.compareTo(accessTokenTtl) > 0
                && refreshTokenTtl.compareTo(Duration.ofDays(30)) <= 0
                && accessTokenTtl.getNano() == 0
                && refreshTokenTtl.getNano() == 0;
    }

    @Override
    public String toString() {
        return "JwtProperties[secret=REDACTED, issuer=" + issuer + "]";
    }
}
