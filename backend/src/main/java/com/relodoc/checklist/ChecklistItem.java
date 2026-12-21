package com.relodoc.checklist;

import com.relodoc.cases.RelocationCase;
import com.relodoc.common.persistence.AuditableEntity;
import com.relodoc.template.TemplateItem;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Objects;

@Entity
@Table(name = "checklist_items")
public class ChecklistItem extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private RelocationCase relocationCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_template_item_id")
    private TemplateItem sourceTemplateItem;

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

    @Column(nullable = false)
    private boolean manuallyCompleted;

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

    @Column(nullable = false)
    private int documentRevisionCounter;

    public int nextDocumentRevision() {
        return ++documentRevisionCounter;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private com.relodoc.workspace.CaseMember member;

    @Column(nullable = false)
    private boolean requiresApostille;

    @Column(nullable = false)
    private boolean apostilleDone;

    @Column(nullable = false)
    private boolean requiresTranslation;

    @Column(nullable = false, length = 1000)
    private String translationHintRu = "";

    @Column(nullable = false, length = 1000)
    private String translationHintEn = "";

    @Column(nullable = false)
    private boolean translationDone;

    public com.relodoc.workspace.CaseMember getMember() {
        return member;
    }

    public boolean isRequiresApostille() {
        return requiresApostille;
    }

    public boolean isApostilleDone() {
        return apostilleDone;
    }

    public boolean isRequiresTranslation() {
        return requiresTranslation;
    }

    public boolean isTranslationDone() {
        return translationDone;
    }

    public String getTranslationHintRu() {
        return translationHintRu;
    }

    public String getTranslationHintEn() {
        return translationHintEn;
    }

    public void configureLegalization(
            boolean apostille, boolean translation, String ru, String en) {
        requiresApostille = apostille;
        requiresTranslation = translation;
        translationHintRu = ru;
        translationHintEn = en;
    }

    public void markLegalization(boolean apostille, boolean translation) {
        if (apostille && !requiresApostille || translation && !requiresTranslation)
            throw new IllegalArgumentException("Not applicable");
        apostilleDone = apostille;
        translationDone = translation;
    }

    public static ChecklistItem familyDocument(
            RelocationCase c,
            com.relodoc.workspace.CaseMember member,
            String key,
            int position,
            int phase,
            com.relodoc.template.LocalizedContent content,
            com.relodoc.template.RequirementKnowledge knowledge,
            boolean expiry) {
        var item = action(c, key, position, phase, content, knowledge, false);
        item.member = member;
        item.documentRequired = true;
        item.expiryRequired = expiry;
        item.stepType = StepType.DOCUMENT;
        com.relodoc.workspace.LegalizationRules.initialize(item);
        return item;
    }

    protected ChecklistItem() {}

    public ChecklistItem(RelocationCase relocationCase, TemplateItem source) {
        this.relocationCase = Objects.requireNonNull(relocationCase);
        this.sourceTemplateItem = Objects.requireNonNull(source);
        this.title = source.getTitle();
        this.knowledge = source.getKnowledge();
        this.instructions = source.getInstructions();
        this.position = source.getPosition();
        this.required = source.isRequired();
        this.documentRequired = source.isDocumentRequired();
        this.expiryRequired = source.isExpiryRequired();
        this.stepType = source.getStepType();
        this.phase = source.getPhase();
        this.stepKey = source.getStepKey();
        this.localization = source.getLocalization();
        this.member = relocationCase.primaryMember();
        com.relodoc.workspace.LegalizationRules.initialize(this);
    }

    public ChecklistItem(
            RelocationCase relocationCase,
            TemplateItem source,
            int position,
            int phase,
            com.relodoc.template.RequirementKnowledge knowledge) {
        this(relocationCase, source);
        this.position = position;
        this.phase = phase;
        this.knowledge = knowledge;
    }

    public static ChecklistItem action(
            RelocationCase c,
            String key,
            int position,
            int phase,
            com.relodoc.template.LocalizedContent content,
            com.relodoc.template.RequirementKnowledge knowledge,
            boolean completed) {
        var i = new ChecklistItem();
        i.relocationCase = c;
        i.member = c.primaryMember();
        i.stepKey = key;
        i.position = position;
        i.phase = phase;
        i.localization = content;
        i.title = content.ru().title();
        i.instructions = content.ru().body();
        i.required = true;
        i.stepType = StepType.ACTION;
        i.knowledge = knowledge;
        i.manuallyCompleted = completed;
        return i;
    }

    public void makeOptionalPlanning() {
        this.required = false;
    }

    public RelocationCase getRelocationCase() {
        return relocationCase;
    }

    public TemplateItem getSourceTemplateItem() {
        return sourceTemplateItem;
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

    public boolean isManuallyCompleted() {
        return manuallyCompleted;
    }

    public void setManuallyCompleted(boolean completed) {
        if (documentRequired) {
            throw new IllegalStateException("Document steps cannot be completed manually");
        }
        this.manuallyCompleted = completed;
    }
}
