package com.relodoc.cases;

import com.relodoc.template.RequirementKnowledge;

import java.time.*;
import java.time.temporal.ChronoUnit;

public record Freshness(
        LocalDate earliestSafeIssueDate,
        Long daysUntilSafeIssue,
        Long daysUntilSubmission,
        boolean expiresBeforeSubmission) {
    public static Freshness calculate(
            RequirementKnowledge rule, LocalDate target, LocalDate expires, LocalDate today) {
        if (target == null) return new Freshness(null, null, null, false);
        LocalDate earliest = null;
        if (rule.validityDays() != null) earliest = target.minusDays(rule.validityDays());
        else if (rule.validityMonths() != null) {
            earliest = target.minusMonths(rule.validityMonths());
            while (earliest.plusMonths(rule.validityMonths()).isBefore(target))
                earliest = earliest.plusDays(1);
        }
        return new Freshness(
                earliest,
                earliest == null ? null : ChronoUnit.DAYS.between(today, earliest),
                ChronoUnit.DAYS.between(today, target),
                expires != null && expires.isBefore(target));
    }
}
