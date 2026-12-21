package com.relodoc.checklist;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public final class ChecklistDtos {
    private ChecklistDtos() {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "ChecklistDtosUpdate")
    public record Update(boolean completed, @NotNull Long version) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "ChecklistDtosView")
    public record View(
            UUID id,
            String title,
            String instructions,
            int position,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired,
            boolean completed,
            Long version,
            com.relodoc.template.RequirementKnowledge knowledge,
            List<Integer> unmetDependencyPositions,
            StepType stepType,
            int phase,
            String stepKey,
            com.relodoc.template.LocalizedContent localization,
            UUID dependsOnItemId,
            List<UUID> dependsOnItemIds,
            com.relodoc.cases.Freshness freshness) {
        public View(
                UUID id,
                String title,
                String instructions,
                int position,
                boolean required,
                boolean documentRequired,
                boolean expiryRequired,
                boolean completed,
                Long version,
                com.relodoc.template.RequirementKnowledge knowledge,
                List<Integer> unmetDependencyPositions) {
            this(
                    id,
                    title,
                    instructions,
                    position,
                    required,
                    documentRequired,
                    expiryRequired,
                    completed,
                    version,
                    knowledge,
                    unmetDependencyPositions,
                    documentRequired ? StepType.DOCUMENT : StepType.ACTION,
                    2,
                    null,
                    com.relodoc.template.LocalizedContent.same(
                            title, instructions, knowledge.validityNote()),
                    null,
                    List.of(),
                    new com.relodoc.cases.Freshness(null, null, null, false));
        }

        public View(
                UUID id,
                String title,
                String instructions,
                int position,
                boolean required,
                boolean documentRequired,
                boolean expiryRequired,
                boolean completed,
                Long version) {
            this(
                    id,
                    title,
                    instructions,
                    position,
                    required,
                    documentRequired,
                    expiryRequired,
                    completed,
                    version,
                    com.relodoc.template.RequirementKnowledge.EMPTY,
                    List.of());
        }
    }
}
