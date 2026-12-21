package com.relodoc.workspace;

import com.relodoc.cases.CaseDtos;
import com.relodoc.document.*;

import jakarta.validation.constraints.*;

import java.time.*;
import java.util.*;

public final class ShareDtos {
    private ShareDtos() {}

    public record Create(@Min(1) @Max(720) int hours) {}

    public record Link(UUID id, Instant createdAt, Instant expiresAt, Instant revokedAt) {}

    public record Created(Link link, String token) {}

    public record Review(ReviewDecision decision, String comment, Instant createdAt) {}

    public record File(
            UUID id,
            UUID checklistItemId,
            String originalFilename,
            String contentType,
            long sizeBytes,
            DocumentStatus status,
            int uploadRevision,
            LocalDate expiresOn,
            List<Review> reviews) {}

    public record Shared(
            CaseDtos.View relocationCase,
            WorkspaceDtos.View workspace,
            List<File> documents,
            Instant expiresAt,
            int selfPreparedPercent,
            int expertReviewedPercent) {}
}
