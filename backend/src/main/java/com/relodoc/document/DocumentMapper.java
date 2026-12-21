package com.relodoc.document;

import org.springframework.stereotype.Component;

@Component
public class DocumentMapper {
    private final DocumentReviewRepository reviews;

    public DocumentMapper(DocumentReviewRepository r) {
        reviews = r;
    }

    public DocumentDtos.View view(Document d) {
        return new DocumentDtos.View(
                d.getId(),
                d.getChecklistItem().getId(),
                new DocumentDtos.Context(
                        d.getChecklistItem().getRelocationCase().getId(),
                        d.getChecklistItem().getRelocationCase().getTitle(),
                        d.getChecklistItem().getRelocationCase().getCountryCode(),
                        d.getChecklistItem().getTitle(),
                        d.getChecklistItem().getInstructions(),
                        d.getChecklistItem().getRelocationCase().getOwner().getDisplayName(),
                        d.getChecklistItem().getLocalization()),
                d.getOriginalFilename(),
                d.getContentType(),
                d.getSizeBytes(),
                d.getSha256(),
                d.getExpiresOn(),
                d.getStatus(),
                d.getVersion(),
                reviews.findByDocumentIdOrderByCreatedAtDesc(d.getId()).stream()
                        .map(
                                r ->
                                        new DocumentDtos.ReviewView(
                                                r.getId(),
                                                r.getReviewer().getId(),
                                                r.getDecision(),
                                                r.getComment(),
                                                r.getDocumentVersion(),
                                                r.getCreatedAt()))
                        .toList(),
                d.getUploadRevision(),
                d.getIssuedOn());
    }
}
