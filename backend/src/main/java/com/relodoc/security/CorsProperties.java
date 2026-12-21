package com.relodoc.security;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.util.List;

@Validated
@ConfigurationProperties("app.security")
public record CorsProperties(
        @NotEmpty List<String> allowedOrigins, boolean cookieSecure, String publicAppUrl) {
    public CorsProperties(java.util.List<String> allowedOrigins, boolean cookieSecure) {
        this(allowedOrigins, cookieSecure, "");
    }

    @org.springframework.boot.context.properties.bind.ConstructorBinding
    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        if (publicAppUrl != null && !publicAppUrl.isBlank()) {
            java.net.URI u = java.net.URI.create(publicAppUrl.strip());
            if (u.getHost() == null
                    || u.getUserInfo() != null
                    || u.getQuery() != null
                    || u.getFragment() != null
                    || u.getPath() != null && !u.getPath().isEmpty() && !u.getPath().equals("/")
                    || !java.util.List.of("http", "https").contains(u.getScheme()))
                throw new IllegalArgumentException("PUBLIC_APP_URL must be an origin");
            String origin = u.getScheme() + "://" + u.getRawAuthority();
            java.util.ArrayList<String> merged = new java.util.ArrayList<>(allowedOrigins);
            if (!merged.contains(origin)) merged.add(origin);
            allowedOrigins = List.copyOf(merged);
            if ("https".equals(u.getScheme())) cookieSecure = true;
        }
    }

    public boolean permits(String origin) {
        return origin != null && allowedOrigins.contains(origin);
    }

    @AssertTrue(
            message =
                    "Use explicit origins without paths or wildcards; non-loopback origins require"
                            + " HTTPS and secure cookies")
    public boolean isOriginConfigurationValid() {
        if (allowedOrigins.isEmpty()) {
            return false;
        }
        return allowedOrigins.stream()
                .allMatch(
                        value -> {
                            try {
                                URI uri = URI.create(value);
                                boolean loopback =
                                        "localhost".equals(uri.getHost())
                                                || "127.0.0.1".equals(uri.getHost())
                                                || "[::1]".equals(uri.getHost());
                                boolean https = "https".equals(uri.getScheme());
                                return uri.getHost() != null
                                        && uri.getUserInfo() == null
                                        && (uri.getRawPath() == null || uri.getRawPath().isEmpty())
                                        && uri.getQuery() == null
                                        && uri.getFragment() == null
                                        && (https || (loopback && "http".equals(uri.getScheme())))
                                        && (loopback || cookieSecure);
                            } catch (IllegalArgumentException ex) {
                                return false;
                            }
                        });
    }
}
