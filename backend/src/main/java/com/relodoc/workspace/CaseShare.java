package com.relodoc.workspace;

import com.relodoc.cases.RelocationCase;
import com.relodoc.common.persistence.AuditableEntity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "case_shares")
public class CaseShare extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private RelocationCase relocationCase;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column private Instant revokedAt;

    protected CaseShare() {}

    public CaseShare(RelocationCase c, String hash, Instant expires) {
        relocationCase = c;
        tokenHash = hash;
        expiresAt = expires;
    }

    public RelocationCase getRelocationCase() {
        return relocationCase;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) revokedAt = now;
    }
}
