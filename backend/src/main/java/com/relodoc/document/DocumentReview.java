package com.relodoc.document;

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
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "document_reviews")
public class DocumentReview {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private ReviewDecision decision;

    @Column(length = 2000, updatable = false)
    private String comment;

    @Column(nullable = false, updatable = false)
    private long documentVersion;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected DocumentReview() {}

    public DocumentReview(
            Document document,
            User reviewer,
            ReviewDecision decision,
            String comment,
            long documentVersion,
            Instant now) {
        if (documentVersion < 1
                || (decision == ReviewDecision.REJECTED
                        && (comment == null || comment.isBlank()))) {
            throw new IllegalArgumentException(
                    "Rejected reviews require a comment and a positive document version");
        }
        this.document = Objects.requireNonNull(document);
        this.reviewer = Objects.requireNonNull(reviewer);
        this.decision = Objects.requireNonNull(decision);
        this.comment = comment == null ? null : comment.strip();
        this.documentVersion = documentVersion;
        this.createdAt = Objects.requireNonNull(now);
    }

    public UUID getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public User getReviewer() {
        return reviewer;
    }

    public ReviewDecision getDecision() {
        return decision;
    }

    public String getComment() {
        return comment;
    }

    public long getDocumentVersion() {
        return documentVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
