package com.relodoc.workspace;

import jakarta.validation.constraints.*;

import java.time.*;
import java.util.*;

public final class WorkspaceDtos {
    private WorkspaceDtos() {}

    public record MemberCreate(
            @NotNull CaseMember.Role role, @NotBlank @Size(max = 100) String displayName) {}

    public record Dates(
            @NotNull Long version, LocalDate plannedArrivalDate, LocalDate plannedMoveInDate) {}

    public record LegalizationUpdate(
            @NotNull Long version, boolean apostilleDone, boolean translationDone) {}

    public record Member(UUID id, CaseMember.Role role, String displayName, Instant removedAt) {}

    public record Legalization(
            UUID itemId,
            UUID memberId,
            boolean requiresApostille,
            boolean apostilleDone,
            boolean requiresTranslation,
            String translationHintRu,
            String translationHintEn,
            boolean translationDone,
            Long version) {}

    public record View(
            LocalDate plannedArrivalDate,
            LocalDate plannedMoveInDate,
            Long version,
            List<Member> members,
            List<Legalization> legalizations,
            CaseTimeline.View timeline) {}
}
