package com.relodoc.template;

import com.relodoc.common.persistence.AuditableEntity;
import com.relodoc.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "requirement_templates")
public class RequirementTemplate extends AuditableEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 2)
    private String countryCode;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(nullable = false)
    private boolean published;

    @Column private Instant archivedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<TemplateItem> items;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private LocalizedContent localization = LocalizedContent.EMPTY;

    public LocalizedContent getLocalization() {
        return localization;
    }

    public void setLocalization(LocalizedContent content) {
        this.localization =
                content == null ? LocalizedContent.same(title, description, "") : content;
    }

    protected RequirementTemplate() {}

    public RequirementTemplate(
            String countryCode, String title, String description, User createdBy) {
        this.countryCode = Objects.requireNonNull(countryCode).toUpperCase(Locale.ROOT);
        this.title = Objects.requireNonNull(title).strip();
        this.description = Objects.requireNonNull(description);
        this.createdBy = createdBy;
        this.items = new ArrayList<>();
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPublished() {
        return published;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public List<TemplateItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void update(String title, String description) {
        this.title = Objects.requireNonNull(title).strip();
        this.description = Objects.requireNonNull(description);
    }

    public void replaceItems(List<TemplateItem> replacement) {
        List<TemplateItem> snapshot = List.copyOf(replacement);
        this.items.clear();
        for (TemplateItem item : snapshot) {
            item.attachTo(this);
            this.items.add(item);
        }
    }

    public void publish() {
        if (archivedAt != null || items.stream().noneMatch(TemplateItem::isRequired)) {
            throw new IllegalStateException(
                    "A published template needs a required item and cannot be archived");
        }
        this.published = true;
    }

    public void unpublish() {
        this.published = false;
    }

    public void archive(Instant now) {
        this.archivedAt = Objects.requireNonNull(now);
        this.published = false;
    }
}
