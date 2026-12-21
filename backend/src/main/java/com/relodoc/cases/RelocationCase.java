package com.relodoc.cases;

import com.relodoc.checklist.ChecklistItem;
import com.relodoc.common.persistence.AuditableEntity;
import com.relodoc.template.RequirementTemplate;
import com.relodoc.template.TemplateItem;
import com.relodoc.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "relocation_cases")
public class RelocationCase extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private RequirementTemplate template;

    @Column(nullable = false)
    private long templateVersion;

    @Column(nullable = false, length = 160)
    private String title;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 2)
    private String countryCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CaseStatus status;

    @OneToMany(mappedBy = "relocationCase", cascade = CascadeType.PERSIST)
    @OrderBy("position ASC")
    private List<ChecklistItem> items;

    @Column private java.time.LocalDate plannedSubmissionOn;

    public java.time.LocalDate getPlannedSubmissionOn() {
        return plannedSubmissionOn;
    }

    public void setPlannedSubmissionOn(java.time.LocalDate date) {
        this.plannedSubmissionOn = date;
    }

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private CaseIntake intake;

    public CaseIntake getIntake() {
        return intake;
    }

    public void configure(CaseIntake intake) {
        this.intake = intake;
        this.items = new ArrayList<>(new CasePlanner().plan(this, template, intake));
    }

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private com.relodoc.template.LocalizedContent routeLocalization =
            com.relodoc.template.LocalizedContent.EMPTY;

    public com.relodoc.template.LocalizedContent getRouteLocalization() {
        return routeLocalization;
    }

    @Column private java.time.LocalDate plannedArrivalDate;
    @Column private java.time.LocalDate plannedMoveInDate;

    @OneToMany(mappedBy = "relocationCase", cascade = CascadeType.PERSIST)
    private List<com.relodoc.workspace.CaseMember> members = new ArrayList<>();

    public java.time.LocalDate getPlannedArrivalDate() {
        return plannedArrivalDate;
    }

    public java.time.LocalDate getPlannedMoveInDate() {
        return plannedMoveInDate;
    }

    public void setTravelDates(java.time.LocalDate arrival, java.time.LocalDate moveIn) {
        plannedArrivalDate = arrival;
        plannedMoveInDate = moveIn;
    }

    public List<com.relodoc.workspace.CaseMember> getMembers() {
        return Collections.unmodifiableList(members);
    }

    public com.relodoc.workspace.CaseMember primaryMember() {
        return members.stream()
                .filter(m -> m.getRole() == com.relodoc.workspace.CaseMember.Role.PRIMARY)
                .findFirst()
                .orElse(null);
    }

    public void addFamilyMember(com.relodoc.workspace.CaseMember m) {
        members.add(m);
        items.addAll(com.relodoc.workspace.FamilySteps.generate(this, m));
    }

    protected RelocationCase() {}

    public RelocationCase(User owner, RequirementTemplate template, String title) {
        this.owner = Objects.requireNonNull(owner);
        this.template = Objects.requireNonNull(template);
        this.templateVersion = template.getVersion();
        this.routeLocalization =
                template.getLocalization().ru().title().isBlank()
                        ? com.relodoc.template.LocalizedContent.same(
                                template.getTitle(), template.getDescription(), "")
                        : template.getLocalization();
        this.title = Objects.requireNonNull(title).strip();
        this.countryCode = template.getCountryCode();
        this.status = CaseStatus.ACTIVE;
        this.members.add(
                new com.relodoc.workspace.CaseMember(
                        this,
                        com.relodoc.workspace.CaseMember.Role.PRIMARY,
                        owner.getDisplayName()));
        this.items = new ArrayList<>();
        for (TemplateItem item : template.getItems()) {
            this.items.add(new ChecklistItem(this, item));
        }
    }

    public User getOwner() {
        return owner;
    }

    public RequirementTemplate getTemplate() {
        return template;
    }

    public long getTemplateVersion() {
        return templateVersion;
    }

    public String getTitle() {
        return title;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public CaseStatus getStatus() {
        return status;
    }

    public List<ChecklistItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void rename(String title) {
        this.title = Objects.requireNonNull(title).strip();
    }

    public void setStatus(CaseStatus status) {
        this.status = Objects.requireNonNull(status);
    }
}
