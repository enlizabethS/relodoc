package com.relodoc.dashboard;

import com.relodoc.cases.CaseDtos;
import com.relodoc.document.DocumentDtos;

import java.time.LocalDate;
import java.util.*;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record NextAction(
            UUID caseId,
            String caseTitle,
            UUID itemId,
            int position,
            String title,
            String reason,
            com.relodoc.template.LocalizedContent localization) {}

    public record DeadlineRisk(
            UUID documentId,
            UUID caseId,
            String filename,
            LocalDate expiresOn,
            LocalDate plannedSubmissionOn,
            String reason,
            com.relodoc.cases.Freshness freshness) {}

    public record View(
            List<CaseDtos.View> cases,
            Map<String, Long> documentCounts,
            List<DocumentDtos.View> expiryWarnings,
            long unreadNotifications,
            List<NextAction> nextActions,
            List<DeadlineRisk> deadlineRisks,
            List<DocumentDtos.View> underReview) {}
}
