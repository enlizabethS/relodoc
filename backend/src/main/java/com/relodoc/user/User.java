package com.relodoc.user;

import com.relodoc.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "users")
public class User extends AuditableEntity {
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled;

    @Column private java.util.UUID demoGroupId;
    @Column private java.time.Instant demoExpiresAt;

    public java.util.UUID getDemoGroupId() {
        return demoGroupId;
    }

    public java.time.Instant getDemoExpiresAt() {
        return demoExpiresAt;
    }

    public boolean isDemo() {
        return demoGroupId != null;
    }

    public void markDemo(java.util.UUID group, java.time.Instant expires) {
        demoGroupId = java.util.Objects.requireNonNull(group);
        demoExpiresAt = java.util.Objects.requireNonNull(expires);
    }

    protected User() {}

    public User(String email, String passwordHash, String displayName, UserRole role) {
        this.email = Objects.requireNonNull(email).strip().toLowerCase(Locale.ROOT);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.displayName = Objects.requireNonNull(displayName).strip();
        this.role = Objects.requireNonNull(role);
        this.enabled = true;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isEnabled() {
        return enabled && (demoExpiresAt == null || demoExpiresAt.isAfter(java.time.Instant.now()));
    }

    public void rename(String name) {
        this.displayName = Objects.requireNonNull(name).strip();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void changePasswordHash(String hash) {
        this.passwordHash = Objects.requireNonNull(hash);
    }
}
