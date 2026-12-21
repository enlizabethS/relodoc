package com.relodoc.dashboard;

import com.relodoc.cases.CaseMapper;
import com.relodoc.cases.CaseStatus;
import com.relodoc.cases.RelocationCaseRepository;
import com.relodoc.document.Document;
import com.relodoc.document.DocumentMapper;
import com.relodoc.document.DocumentRepository;
import com.relodoc.document.DocumentStatus;
import com.relodoc.notification.NotificationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DashboardService {
    private final RelocationCaseRepository cases;
    private final CaseMapper mapper;
    private final DocumentRepository docs;
    private final DocumentMapper documentMapper;
    private final NotificationRepository notifications;
    private final Clock clock;

    public DashboardService(
            RelocationCaseRepository c,
            CaseMapper m,
            DocumentRepository d,
            DocumentMapper dm,
            NotificationRepository n,
            Clock clock) {
        cases = c;
        mapper = m;
        docs = d;
        documentMapper = dm;
        notifications = n;
        this.clock = clock;
    }

    public DashboardDtos.View get(UUID owner) {
        var cs = cases.findByOwnerIdAndStatus(owner, CaseStatus.ACTIVE);
        List<Document> all = new ArrayList<>();
        for (var c : cs)
            all.addAll(docs.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(c.getId()));
        all = new ArrayList<>(com.relodoc.document.DocumentVersions.current(all));
        final var current = all;
        Map<String, Long> counts = new LinkedHashMap<>();
        for (var s : DocumentStatus.values())
            counts.put(s.name(), current.stream().filter(d -> d.getStatus() == s).count());
        var views = cs.stream().map(mapper::view).toList();
        List<DashboardDtos.NextAction> actions = new ArrayList<>();
        List<DashboardDtos.DeadlineRisk> risks = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);
        for (var c : views) {
            c.items().stream()
                    .filter(i -> !i.completed() && i.unmetDependencyPositions().isEmpty())
                    .filter(
                            i ->
                                    current.stream()
                                            .noneMatch(
                                                    d ->
                                                            d.getChecklistItem()
                                                                            .getId()
                                                                            .equals(i.id())
                                                                    && d.getStatus()
                                                                            == DocumentStatus
                                                                                    .UNDER_REVIEW))
                    .findFirst()
                    .ifPresent(
                            i -> {
                                boolean rejected =
                                        current.stream()
                                                .anyMatch(
                                                        d ->
                                                                d.getChecklistItem()
                                                                                .getId()
                                                                                .equals(i.id())
                                                                        && d.getStatus()
                                                                                == DocumentStatus
                                                                                        .REJECTED);
                                actions.add(
                                        new DashboardDtos.NextAction(
                                                c.id(),
                                                c.title(),
                                                i.id(),
                                                i.position(),
                                                i.title(),
                                                rejected
                                                        ? "Исправьте документ по комментарию"
                                                                + " эксперта"
                                                        : i.documentRequired()
                                                                ? "Подготовьте действующую копию и"
                                                                        + " отправьте на проверку"
                                                                : "Выполните инструкцию и отметьте"
                                                                        + " этап",
                                                i.localization()));
                            });
        }
        for (var d : all) {
            var expiry = d.getExpiresOn();
            var planned = d.getChecklistItem().getRelocationCase().getPlannedSubmissionOn();
            if (expiry != null
                    && (expiry.isBefore(today)
                            || !expiry.isAfter(today.plusDays(30))
                            || planned != null && expiry.isBefore(planned)))
                risks.add(
                        new DashboardDtos.DeadlineRisk(
                                d.getId(),
                                d.getChecklistItem().getRelocationCase().getId(),
                                d.getOriginalFilename(),
                                expiry,
                                planned,
                                expiry.isBefore(today)
                                        ? "Документ просрочен"
                                        : planned != null && expiry.isBefore(planned)
                                                ? "Срок истекает до плановой подачи"
                                                : "Истекает в ближайшие 30 дней",
                                com.relodoc.cases.Freshness.calculate(
                                        d.getChecklistItem().getKnowledge(),
                                        planned,
                                        expiry,
                                        today)));
        }
        risks.sort(java.util.Comparator.comparing(DashboardDtos.DeadlineRisk::expiresOn));
        return new DashboardDtos.View(
                views,
                counts,
                current.stream()
                        .filter(
                                d ->
                                        d.getExpiresOn() != null
                                                && !d.getExpiresOn().isAfter(today.plusDays(30)))
                        .map(documentMapper::view)
                        .toList(),
                notifications.countVisibleUnread(owner),
                actions,
                risks,
                current.stream()
                        .filter(d -> d.getStatus() == DocumentStatus.UNDER_REVIEW)
                        .map(documentMapper::view)
                        .toList());
    }
}
