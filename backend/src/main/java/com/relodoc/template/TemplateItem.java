package com.relodoc.template;

import com.relodoc.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Objects;

@Entity
@Table(name = "template_items")
public class TemplateItem extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private RequirementTemplate template;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String instructions;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean required;

    @Column(nullable = false)
    private boolean documentRequired;

    @Column(nullable = false)
    private boolean expiryRequired;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private com.relodoc.template.RequirementKnowledge knowledge =
            com.relodoc.template.RequirementKnowledge.EMPTY;

    public com.relodoc.template.RequirementKnowledge getKnowledge() {
        return knowledge;
    }

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false, length = 16)
    private com.relodoc.checklist.StepType stepType = com.relodoc.checklist.StepType.ACTION;

    @Column(nullable = false)
    private int phase = 2;

    @Column(length = 40)
    private String stepKey;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private com.relodoc.template.LocalizedContent localization =
            com.relodoc.template.LocalizedContent.EMPTY;

    public com.relodoc.checklist.StepType getStepType() {
        return stepType;
    }

    public int getPhase() {
        return phase;
    }

    public String getStepKey() {
        return stepKey;
    }

    public com.relodoc.template.LocalizedContent getLocalization() {
        return localization;
    }

    protected TemplateItem() {}

    public TemplateItem(
            String title,
            String instructions,
            int position,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired) {
        if (position < 1 || (expiryRequired && !documentRequired)) {
            throw new IllegalArgumentException("Invalid template item requirements");
        }
        this.title = Objects.requireNonNull(title).strip();
        this.instructions = Objects.requireNonNull(instructions);
        this.position = position;
        this.required = required;
        this.documentRequired = documentRequired;
        this.stepType =
                documentRequired
                        ? com.relodoc.checklist.StepType.DOCUMENT
                        : com.relodoc.checklist.StepType.ACTION;
        this.localization = com.relodoc.template.LocalizedContent.same(title, instructions, "");
        this.expiryRequired = expiryRequired;
    }

    public TemplateItem(
            String title,
            String instructions,
            int position,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired,
            RequirementKnowledge knowledge) {
        this(title, instructions, position, required, documentRequired, expiryRequired);
        this.knowledge = knowledge == null ? RequirementKnowledge.EMPTY : knowledge;
        if (this.knowledge.dependsOnPositions().stream().anyMatch(p -> p >= position))
            throw new IllegalArgumentException("Dependencies must precede the step");
    }

    public TemplateItem(
            String title,
            String instructions,
            int position,
            boolean required,
            boolean documentRequired,
            boolean expiryRequired,
            RequirementKnowledge knowledge,
            int phase,
            String stepKey,
            LocalizedContent localization) {
        this(title, instructions, position, required, documentRequired, expiryRequired, knowledge);
        if (phase < 1 || phase > 4 || stepKey != null && (!stepKey.matches("[A-Z_]{1,40}")))
            throw new IllegalArgumentException("Invalid phase or key");
        this.phase = phase;
        this.stepKey = stepKey;
        this.localization =
                localization == null
                        ? LocalizedContent.same(title, instructions, this.knowledge.validityNote())
                        : localization;
    }

    public RequirementTemplate getTemplate() {
        return template;
    }

    public String getTitle() {
        return title;
    }

    public String getInstructions() {
        return instructions;
    }

    public int getPosition() {
        return position;
    }

    public boolean isRequired() {
        return required;
    }

    public boolean isDocumentRequired() {
        return documentRequired;
    }

    public boolean isExpiryRequired() {
        return expiryRequired;
    }

    void attachTo(RequirementTemplate template) {
        this.template = Objects.requireNonNull(template);
    }
}
