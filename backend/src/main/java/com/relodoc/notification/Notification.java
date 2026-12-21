package com.relodoc.notification;

import com.relodoc.document.Document;
import com.relodoc.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32, updatable = false)
    private NotificationKind kind;

    @Column(updatable = false)
    private LocalDate expiresOn;

    @Column(updatable = false)
    private Long documentVersion;

    @Column private Instant readAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Notification() {}

    public Notification(
            User user, Document document, NotificationKind kind, LocalDate expiresOn, Instant now) {
        this.user = Objects.requireNonNull(user);
        this.document = Objects.requireNonNull(document);
        this.kind = Objects.requireNonNull(kind);
        this.expiresOn = Objects.requireNonNull(expiresOn);
        this.createdAt = Objects.requireNonNull(now);
    }

    public static Notification status(
            User user, Document document, NotificationKind kind, long version, Instant now) {
        Notification n = new Notification();
        n.user = user;
        n.document = document;
        n.kind = kind;
        n.documentVersion = version;
        n.createdAt = now;
        return n;
    }

    public Long getDocumentVersion() {
        return documentVersion;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Document getDocument() {
        return document;
    }

    public NotificationKind getKind() {
        return kind;
    }

    public LocalDate getExpiresOn() {
        return expiresOn;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = Objects.requireNonNull(now);
        }
    }
}
