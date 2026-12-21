package com.relodoc.workspace;

import com.relodoc.cases.RelocationCase;
import com.relodoc.common.persistence.AuditableEntity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "case_members")
public class CaseMember extends AuditableEntity {
    public enum Role {
        PRIMARY,
        SPOUSE,
        CHILD
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private RelocationCase relocationCase;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(nullable = false, length = 100)
    private String displayName;

    @Column private Instant removedAt;

    protected CaseMember() {}

    public CaseMember(RelocationCase c, Role role, String name) {
        this.relocationCase = c;
        this.role = role;
        this.displayName = name.strip();
    }

    public RelocationCase getRelocationCase() {
        return relocationCase;
    }

    public Role getRole() {
        return role;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Instant getRemovedAt() {
        return removedAt;
    }

    public void remove(Instant now) {
        if (role == Role.PRIMARY)
            throw new IllegalStateException("Primary member cannot be removed");
        removedAt = now;
    }
}
