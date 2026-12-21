package com.relodoc.cases;

import com.relodoc.checklist.ChecklistDtos;
import com.relodoc.document.DocumentRepository;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@Component
public class CaseMapper {
    private final DocumentRepository documents;
    private final Clock clock;

    public CaseMapper(DocumentRepository documents, Clock clock) {
        this.documents = documents;
        this.clock = clock;
    }

    public CaseDtos.View view(RelocationCase c) {
        var docs =
                com.relodoc.document.DocumentVersions.current(
                        documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(c.getId()));
        LocalDate today = LocalDate.now(clock);
        LocalDate validOn =
                c.getPlannedSubmissionOn() != null && c.getPlannedSubmissionOn().isAfter(today)
                        ? c.getPlannedSubmissionOn()
                        : today;
        Set<UUID> readyDocumentItems =
                docs.stream()
                        .filter(d -> d.isValidOn(validOn))
                        .map(d -> d.getChecklistItem().getId())
                        .collect(java.util.stream.Collectors.toSet());
        Map<Integer, UUID> itemIds = new HashMap<>();
        c.getItems().forEach(i -> itemIds.put(i.getPosition(), i.getId()));
        List<ChecklistDtos.View> items = new ArrayList<>();
        Map<Integer, Boolean> ready = new HashMap<>();
        for (var i :
                c.getItems().stream()
                        .sorted(
                                Comparator.comparingInt(
                                        com.relodoc.checklist.ChecklistItem::getPosition))
                        .toList()) {
            var unmet =
                    i.getKnowledge().dependsOnPositions().stream()
                            .filter(p -> !ready.getOrDefault(p, false))
                            .toList();
            boolean completed =
                    unmet.isEmpty()
                            && (i.isDocumentRequired()
                                    ? readyDocumentItems.contains(i.getId())
                                    : i.isManuallyCompleted());
            ready.put(i.getPosition(), completed);
            items.add(
                    new ChecklistDtos.View(
                            i.getId(),
                            i.getTitle(),
                            i.getInstructions(),
                            i.getPosition(),
                            i.isRequired(),
                            i.isDocumentRequired(),
                            i.isExpiryRequired(),
                            completed,
                            i.getVersion(),
                            i.getKnowledge(),
                            unmet,
                            i.getStepType(),
                            i.getPhase(),
                            i.getStepKey(),
                            i.getLocalization(),
                            i.getKnowledge().dependsOnPositions().stream()
                                    .map(itemIds::get)
                                    .filter(Objects::nonNull)
                                    .findFirst()
                                    .orElse(null),
                            i.getKnowledge().dependsOnPositions().stream()
                                    .map(itemIds::get)
                                    .filter(Objects::nonNull)
                                    .toList(),
                            Freshness.calculate(
                                    i.getKnowledge(),
                                    c.getPlannedSubmissionOn(),
                                    docs.stream()
                                            .filter(
                                                    d ->
                                                            d.getChecklistItem()
                                                                    .getId()
                                                                    .equals(i.getId()))
                                            .map(com.relodoc.document.Document::getExpiresOn)
                                            .filter(Objects::nonNull)
                                            .findFirst()
                                            .orElse(null),
                                    today)));
        }
        long required = items.stream().filter(ChecklistDtos.View::required).count();
        long completed = items.stream().filter(i -> i.required() && i.completed()).count();
        return new CaseDtos.View(
                c.getId(),
                c.getTitle(),
                c.getCountryCode(),
                c.getStatus(),
                c.getTemplateVersion(),
                c.getVersion(),
                required == 0 ? 0 : (int) (100 * completed / required),
                items,
                c.getPlannedSubmissionOn(),
                c.getIntake(),
                c.getPlannedSubmissionOn(),
                c.getRouteLocalization());
    }
}
