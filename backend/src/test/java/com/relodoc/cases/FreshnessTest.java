package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;

import com.relodoc.template.RequirementKnowledge;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

class FreshnessTest {
    private RequirementKnowledge rule(Integer days, Integer months) {
        return new RequirementKnowledge(null, null, days, months, "", List.of());
    }

    @Test
    void dayRuleComputesSafeWindowAndCountsRemainingDays() {
        var f =
                Freshness.calculate(
                        rule(90, null),
                        LocalDate.of(2027, 4, 1),
                        LocalDate.of(2027, 3, 31),
                        LocalDate.of(2026, 12, 18));
        assertThat(f.earliestSafeIssueDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(f.daysUntilSafeIssue()).isEqualTo(14);
        assertThat(f.expiresBeforeSubmission()).isTrue();
    }

    @Test
    void calendarMonthInverseNeverReturnsAnIssueDateThatStillExpiresTooEarly() {
        var f =
                Freshness.calculate(
                        rule(null, 3), LocalDate.of(2027, 5, 31), null, LocalDate.of(2027, 1, 1));
        assertThat(f.earliestSafeIssueDate()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(f.earliestSafeIssueDate().minusDays(1).plusMonths(3))
                .isBefore(LocalDate.of(2027, 5, 31));
    }

    @Test
    void expiryOnFilingDateIsStillValidAndLeapDatesUseCalendarMonths() {
        var f =
                Freshness.calculate(
                        rule(null, 3),
                        LocalDate.of(2028, 2, 29),
                        LocalDate.of(2028, 2, 29),
                        LocalDate.of(2027, 12, 1));
        assertThat(f.earliestSafeIssueDate()).isEqualTo(LocalDate.of(2027, 11, 29));
        assertThat(f.expiresBeforeSubmission()).isFalse();
    }

    @Test
    void missingTargetOrRuleDoesNotInventValidity() {
        assertThat(
                        Freshness.calculate(rule(90, null), null, null, LocalDate.now())
                                .earliestSafeIssueDate())
                .isNull();
        assertThat(
                        Freshness.calculate(
                                        RequirementKnowledge.EMPTY,
                                        LocalDate.of(2027, 1, 1),
                                        null,
                                        LocalDate.now())
                                .earliestSafeIssueDate())
                .isNull();
    }
}
