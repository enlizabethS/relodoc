package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;

import com.relodoc.template.*;
import com.relodoc.user.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class CasePlannerTest {
    private RequirementTemplate template() {
        var t = new RequirementTemplate("AT", "Route", "", null);
        org.springframework.test.util.ReflectionTestUtils.setField(t, "version", 0L);
        t.replaceItems(
                List.of(
                        item("ELIGIBILITY", 1, 1, false, List.of()),
                        item("HOUSING", 2, 2, true, List.of(1)),
                        item("INSURANCE", 3, 2, true, List.of(1)),
                        item("SUBMISSION", 4, 3, false, List.of(2, 3)),
                        item("REGISTRATION", 5, 4, false, List.of(4))));
        return t;
    }

    private TemplateItem item(
            String key, int position, int phase, boolean doc, List<Integer> deps) {
        return new TemplateItem(
                key,
                "Instructions",
                position,
                true,
                doc,
                doc,
                new RequirementKnowledge("https://example.test", null, null, null, "", deps),
                phase,
                key,
                LocalizedContent.same(key, "Instructions", ""));
    }

    private RelocationCase plan(boolean local, boolean ready) {
        var t = template();
        var c =
                new RelocationCase(
                        new User("a@example.test", "hash", "A", UserRole.USER), t, "Move");
        c.configure(
                new CaseIntake(
                        local ? CaseIntake.Location.DESTINATION : CaseIntake.Location.CONSULAR,
                        ready,
                        ready,
                        ready));
        return c;
    }

    @Test
    void foreignRouteAddsAppointmentAndConditionalDEntryBeforeRegistration() {
        var c = plan(false, false);
        var keys = c.getItems().stream().map(i -> i.getStepKey()).toList();
        assertThat(keys).contains("CONSULAR_APPOINTMENT", "ENTRY_VISA");
        assertThat(keys.indexOf("ENTRY_VISA")).isLessThan(keys.indexOf("REGISTRATION"));
        assertThat(
                        c.getItems().stream()
                                .filter(i -> i.getStepKey().equals("REGISTRATION"))
                                .findFirst()
                                .orElseThrow()
                                .getPhase())
                .isEqualTo(4);
    }

    @Test
    void localRouteDoesNotAssumeConsularVisaAndMovesRegistrationEarlier() {
        var c = plan(true, false);
        assertThat(c.getItems().stream().map(i -> i.getStepKey()))
                .contains("LOCAL_ELIGIBILITY")
                .doesNotContain("CONSULAR_APPOINTMENT", "ENTRY_VISA");
        assertThat(
                        c.getItems().stream()
                                .filter(i -> i.getStepKey().equals("REGISTRATION"))
                                .findFirst()
                                .orElseThrow()
                                .getPhase())
                .isEqualTo(1);
    }

    @Test
    void existingArrangementsCompleteActionsWithoutApprovingEvidence() {
        var c = plan(false, true);
        assertThat(c.getItems().stream().filter(i -> i.getStepKey().startsWith("PREPARE_")))
                .allMatch(i -> i.isManuallyCompleted());
        assertThat(c.getItems().stream().filter(i -> i.isDocumentRequired()))
                .noneMatch(i -> i.isManuallyCompleted());
    }

    @Test
    void allDependenciesReferenceAnEarlierGeneratedPosition() {
        for (boolean local : List.of(true, false)) {
            var c = plan(local, false);
            for (var i : c.getItems())
                assertThat(i.getKnowledge().dependsOnPositions())
                        .allMatch(p -> p < i.getPosition());
        }
    }

    @Test
    void cyclesAreRejectedInsteadOfProducingAnUnusableCase() {
        var t = template();
        t.replaceItems(
                List.of(
                        item("REGISTRATION", 1, 4, false, List.of()),
                        item("SUBMISSION", 2, 3, false, List.of(1))));
        var c =
                new RelocationCase(
                        new User("b@example.test", "hash", "B", UserRole.USER), t, "Move");
        assertThatThrownBy(() -> c.configure(CaseIntake.DEFAULT))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
