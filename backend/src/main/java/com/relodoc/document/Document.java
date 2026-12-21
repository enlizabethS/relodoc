package com.relodoc.document;

import com.relodoc.checklist.ChecklistItem;
import com.relodoc.common.persistence.AuditableEntity;
import com.relodoc.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "documents")
public class Document extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "checklist_item_id", nullable = false)
    private ChecklistItem checklistItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @Column(nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 64)
    private String sha256;

    @Column private LocalDate expiresOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DocumentStatus status;

    @Column private Instant deletedAt;

    @Column(nullable = false)
    private int uploadRevision = 1;

    @Column private LocalDate issuedOn;

    public int getUploadRevision() {
        return uploadRevision;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public void assignUploadRevision(int revision) {
        if (revision < 1) throw new IllegalArgumentException("Invalid upload revision");
        uploadRevision = revision;
    }

    public void setIssuedOn(LocalDate issuedOn) {
        this.issuedOn = issuedOn;
    }

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @jakarta.persistence.Column(columnDefinition = "jsonb")
    private com.relodoc.preparation.PreCheckReport preCheck;

    public com.relodoc.preparation.PreCheckReport getPreCheck() {
        return preCheck;
    }

    public void setPreCheck(com.relodoc.preparation.PreCheckReport report) {
        this.preCheck = report;
    }

    protected Document() {}

    public Document(
            ChecklistItem checklistItem,
            User uploadedBy,
            String storageKey,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String sha256,
            LocalDate expiresOn) {
        this.checklistItem = Objects.requireNonNull(checklistItem);
        this.uploadedBy = Objects.requireNonNull(uploadedBy);
        if (!checklistItem.isDocumentRequired()
                || sizeBytes <= 0
                || (checklistItem.isExpiryRequired() && expiresOn == null)) {
            throw new IllegalArgumentException("Invalid document metadata");
        }
        this.storageKey = Objects.requireNonNull(storageKey);
        this.originalFilename = Objects.requireNonNull(originalFilename);
        this.contentType = Objects.requireNonNull(contentType);
        this.sizeBytes = sizeBytes;
        this.sha256 = Objects.requireNonNull(sha256);
        this.expiresOn = expiresOn;
        this.status = DocumentStatus.DRAFT;
    }

    public ChecklistItem getChecklistItem() {
        return checklistItem;
    }

    public User getUploadedBy() {
        return uploadedBy;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256() {
        return sha256;
    }

    public LocalDate getExpiresOn() {
        return expiresOn;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void submit() {
        if (deletedAt != null || status != DocumentStatus.DRAFT) {
            throw new IllegalStateException("Only live drafts can be submitted");
        }
        this.status = DocumentStatus.UNDER_REVIEW;
    }

    public void review(ReviewDecision decision) {
        if (deletedAt != null || status != DocumentStatus.UNDER_REVIEW) {
            throw new IllegalStateException("The document is not awaiting review");
        }
        this.status = DocumentStatus.valueOf(Objects.requireNonNull(decision).name());
    }

    public void softDelete(Instant now) {
        if (deletedAt == null) {
            deletedAt = Objects.requireNonNull(now);
        }
    }

    public boolean isValidOn(LocalDate today) {
        return deletedAt == null
                && status == DocumentStatus.APPROVED
                && (expiresOn == null || !expiresOn.isBefore(today));
    }
}
