package com.relodoc.auth.dto;

import com.relodoc.user.User;
import com.relodoc.user.UserRole;

import java.time.Instant;
import java.util.UUID;

public record CurrentUserResponse(
        UUID id,
        String email,
        String displayName,
        UserRole role,
        Instant createdAt,
        boolean demo,
        Instant demoExpiresAt) {
    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getCreatedAt(),
                user.isDemo(),
                user.getDemoExpiresAt());
    }
}
