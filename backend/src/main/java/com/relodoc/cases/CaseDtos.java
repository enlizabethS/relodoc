package com.relodoc.cases;

import com.relodoc.checklist.ChecklistDtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class CaseDtos {
    private CaseDtos() {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "CaseDtosCreate")
    public record Create(
            @NotNull UUID templateId,
            @NotBlank @Size(max = 160) String title,
            @jakarta.validation.Valid CaseIntake intake) {
        public Create(UUID templateId, String title) {
            this(templateId, title, null);
        }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name = "CaseDtosUpdate")
    public record Update(
            @NotBlank @Size(max = 160) String title,
            @NotNull CaseStatus status,
            @NotNull Long version,
            @com.fasterxml.jackson.annotation.JsonAlias("plannedSubmissionOn")
                    java.time.LocalDate targetSubmissionDate) {
        public Update {
            if (targetSubmissionDate != null
                    && (targetSubmissionDate.getYear() < 1900
                            || targetSubmissionDate.getYear() > 2100))
                throw new IllegalArgumentException("Target date must be between 1900 and 2100");
        }

        public java.time.LocalDate plannedSubmissionOn() {
            return targetSubmissionDate;
        }

        public Update(String title, CaseStatus status, Long version) {
            this(title, status, version, null);
        }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name = "CaseDtosView")
    public record View(
            UUID id,
            String title,
            String countryCode,
            CaseStatus status,
            long templateVersion,
            Long version,
            int readiness,
            List<ChecklistDtos.View> items,
            java.time.LocalDate plannedSubmissionOn,
            CaseIntake intake,
            java.time.LocalDate targetSubmissionDate,
            com.relodoc.template.LocalizedContent routeLocalization) {}
}
