package com.relodoc.storage;

import com.relodoc.document.Document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "storage_deletion_tasks")
public class StorageDeletionTask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", unique = true)
    private Document document;

    @Column(nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private Instant nextAttemptAt;

    @Column(length = 500)
    private String lastError;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected StorageDeletionTask() {}

    public StorageDeletionTask(Document document, String storageKey, Instant now) {
        this.document = document;
        this.storageKey = Objects.requireNonNull(storageKey);
        this.nextAttemptAt = Objects.requireNonNull(now);
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void retryAfterFailure(Instant now, String safeError) {
        if (attempts < Integer.MAX_VALUE) {
            attempts++;
        }
        long seconds = Math.min(3600L, 30L * (1L << Math.min(attempts, 7)));
        nextAttemptAt = Objects.requireNonNull(now).plusSeconds(seconds);
        String summary = Objects.requireNonNull(safeError);
        lastError = summary.substring(0, Math.min(500, summary.length()));
    }
}
