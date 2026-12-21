package com.relodoc.document;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.core.io.InputStreamResource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DocumentDtos {
    private DocumentDtos() {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentDtosReview")
    public record Review(
            @NotNull ReviewDecision decision,
            @Size(max = 2000) String comment,
            @NotNull Long version) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentDtosReviewView")
    public record ReviewView(
            UUID id,
            UUID reviewerId,
            ReviewDecision decision,
            String comment,
            long documentVersion,
            Instant createdAt) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentDtosContext")
    public record Context(
            UUID caseId,
            String caseTitle,
            String countryCode,
            String requirementTitle,
            String requirementInstructions,
            String ownerName,
            com.relodoc.template.LocalizedContent requirementLocalization) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentDtosView")
    public record View(
            UUID id,
            UUID checklistItemId,
            Context context,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String sha256,
            LocalDate expiresOn,
            DocumentStatus status,
            Long version,
            List<ReviewView> reviews,
            int uploadRevision,
            LocalDate issuedOn) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentDtosDownload")
    public record Download(
            InputStreamResource resource, String name, String contentType, long size) {}
}
