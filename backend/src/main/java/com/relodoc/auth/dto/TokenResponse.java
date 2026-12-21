package com.relodoc.auth.dto;

import java.time.Instant;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Instant refreshExpiresAt,
        CurrentUserResponse user) {
    @Override
    public String toString() {
        return "TokenResponse[accessToken=REDACTED]";
    }
}
