package com.relodoc.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentReviewRepository extends JpaRepository<DocumentReview, UUID> {
    List<DocumentReview> findByDocumentIdOrderByCreatedAtDesc(UUID documentId);

    Optional<DocumentReview> findByDocumentIdAndDocumentVersion(
            UUID documentId, long documentVersion);
}
