package com.relodoc.template;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TemplateDtos {
    private TemplateDtos() {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "TemplateDtosItem")
    public record Item(
            @NotBlank @Size(max = 160) String title,
            @NotNull @Size(max = 4000) String instructions,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired,
            @Valid RequirementKnowledge knowledge,
            Integer phase,
            String stepKey,
            @Valid LocalizedContent localization) {
        public Item(
                String title,
                String instructions,
                boolean required,
                boolean documentRequired,
                boolean expiryRequired,
                RequirementKnowledge knowledge) {
            this(
                    title,
                    instructions,
                    required,
                    documentRequired,
                    expiryRequired,
                    knowledge,
                    2,
                    null,
                    null);
        }

        public Item(
                String title,
                String instructions,
                boolean required,
                boolean documentRequired,
                boolean expiryRequired) {
            this(
                    title,
                    instructions,
                    required,
                    documentRequired,
                    expiryRequired,
                    RequirementKnowledge.EMPTY);
        }

        public Item {
            if (knowledge == null) knowledge = RequirementKnowledge.EMPTY;
            if (phase == null) phase = 2;
            if (localization == null)
                localization = LocalizedContent.same(title, instructions, knowledge.validityNote());
        }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name = "TemplateDtosWrite")
    public record Write(
            @NotBlank @Size(min = 2, max = 2) String countryCode,
            @NotBlank @Size(max = 160) String title,
            @NotNull @Size(max = 4000) String description,
            boolean published,
            boolean archived,
            @NotNull @Size(min = 1, max = 100) List<@Valid Item> items,
            Long version,
            @Valid LocalizedContent localization) {
        public Write(
                String countryCode,
                String title,
                String description,
                boolean published,
                boolean archived,
                List<Item> items,
                Long version) {
            this(countryCode, title, description, published, archived, items, version, null);
        }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name = "TemplateDtosItemView")
    public record ItemView(
            UUID id,
            String title,
            String instructions,
            int position,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired,
            RequirementKnowledge knowledge,
            com.relodoc.checklist.StepType stepType,
            int phase,
            String stepKey,
            LocalizedContent localization) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "TemplateDtosView")
    public record View(
            UUID id,
            String countryCode,
            String title,
            String description,
            boolean published,
            Instant archivedAt,
            Long version,
            List<ItemView> items,
            LocalizedContent localization) {}
}
