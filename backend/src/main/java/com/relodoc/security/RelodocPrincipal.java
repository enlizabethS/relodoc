package com.relodoc.security;

import com.relodoc.user.User;
import com.relodoc.user.UserRole;

import java.security.Principal;
import java.util.UUID;

public record RelodocPrincipal(UUID id, String email, String displayName, UserRole role)
        implements Principal {
    public static RelodocPrincipal from(User user) {
        return new RelodocPrincipal(
                user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }

    @Override
    public String getName() {
        return id.toString();
    }
}
