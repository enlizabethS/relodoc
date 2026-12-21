package com.relodoc.template;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

class RequirementKnowledgeTest {
    @Test
    void rejectsUnsafeSource() {
        assertThatThrownBy(
                        () ->
                                new RequirementKnowledge(
                                        "javascript:alert(1)", null, null, null, "", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsConflictingValidityUnits() {
        assertThatThrownBy(() -> new RequirementKnowledge(null, null, 90, 3, "", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBackwardOrCyclicOrdering() {
        var k =
                new RequirementKnowledge(
                        "https://oead.at",
                        LocalDate.of(2026, 12, 17),
                        null,
                        3,
                        "calendar months",
                        List.of(2));
        assertThatThrownBy(() -> new TemplateItem("Check", "", 2, true, true, true, k))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void preservesKnowledgeInCaseSnapshot() {
        var k =
                new RequirementKnowledge(
                        "https://oead.at",
                        LocalDate.of(2026, 12, 17),
                        null,
                        3,
                        "calendar months",
                        List.of());
        var source = new TemplateItem("Check", "Steps", 1, true, true, true, k);
        var template = new RequirementTemplate("AT", "Test", "", null);
        template.replaceItems(List.of(source));
        var owner =
                new com.relodoc.user.User(
                        "test@example.test", "hash", "Test", com.relodoc.user.UserRole.USER);
        var c = org.mockito.Mockito.mock(com.relodoc.cases.RelocationCase.class);
        var item = new com.relodoc.checklist.ChecklistItem(c, source);
        assertThat(item.getKnowledge()).isEqualTo(k);
        template.replaceItems(List.of(new TemplateItem("Other", "", 1, true, false, false)));
        assertThat(item.getKnowledge().sourceUrl()).isEqualTo("https://oead.at");
    }
}
