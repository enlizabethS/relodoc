package com.relodoc.preparation;

import com.relodoc.cases.*;
import com.relodoc.checklist.*;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class PreparationService {
    private final RelocationCaseRepository cases;
    private final DocumentRepository documents;
    private final CaseMapper mapper;
    private final ChecklistItemRepository items;
    private final Clock clock;

    @io.swagger.v3.oas.annotations.media.Schema(name = "PreparationView")
    public record View(
            CaseDtos.View relocationCase, int selfPreparedPercent, int expertReviewedPercent) {}

    public PreparationService(
            RelocationCaseRepository c,
            DocumentRepository d,
            CaseMapper m,
            ChecklistItemRepository i,
            Clock clock) {
        cases = c;
        documents = d;
        mapper = m;
        items = i;
        this.clock = clock;
    }

    private RelocationCase owned(UUID owner, UUID id) {
        return cases.findByIdAndOwnerId(id, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public View get(UUID owner, UUID id) {
        return view(owned(owner, id));
    }

    public List<View> dashboard(UUID owner) {
        return cases.findByOwnerIdAndStatus(owner, CaseStatus.ACTIVE).stream()
                .map(this::view)
                .toList();
    }

    public List<Document> preparedDocuments(RelocationCase c) {
        var validOn = LocalDate.now(clock);
        if (c.getPlannedSubmissionOn() != null && c.getPlannedSubmissionOn().isAfter(validOn))
            validOn = c.getPlannedSubmissionOn();
        final LocalDate date = validOn;
        return DocumentVersions.current(
                        documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(c.getId()))
                .stream()
                .filter(
                        d ->
                                (d.getPreCheck() == null || d.getPreCheck().usable())
                                        && (d.getExpiresOn() == null
                                                || !d.getExpiresOn().isBefore(date))
                                        && (!d.getChecklistItem().isExpiryRequired()
                                                || d.getExpiresOn() != null)
                                        && (!d.getChecklistItem().isRequiresApostille()
                                                || d.getChecklistItem().isApostilleDone())
                                        && (!d.getChecklistItem().isRequiresTranslation()
                                                || d.getChecklistItem().isTranslationDone()))
                .toList();
    }

    public View view(RelocationCase c) {
        var old = mapper.view(c);
        var current =
                DocumentVersions.current(
                        documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(c.getId()));
        Set<UUID> fileReady =
                preparedDocuments(c).stream()
                        .map(d -> d.getChecklistItem().getId())
                        .collect(java.util.stream.Collectors.toSet());
        Map<Integer, Boolean> ready = new HashMap<>();
        var projected = new ArrayList<ChecklistDtos.View>();
        for (var i : old.items()) {
            var unmet =
                    i.knowledge().dependsOnPositions().stream()
                            .filter(pos -> !ready.getOrDefault(pos, false))
                            .toList();
            boolean done =
                    unmet.isEmpty()
                            && (i.documentRequired()
                                    ? fileReady.contains(i.id())
                                    : c.getItems().stream()
                                            .anyMatch(
                                                    entity ->
                                                            entity.getId().equals(i.id())
                                                                    && entity
                                                                            .isManuallyCompleted()));
            ready.put(i.position(), done);
            projected.add(
                    new ChecklistDtos.View(
                            i.id(),
                            i.title(),
                            i.instructions(),
                            i.position(),
                            i.required(),
                            i.documentRequired(),
                            i.expiryRequired(),
                            done,
                            i.version(),
                            i.knowledge(),
                            unmet,
                            i.stepType(),
                            i.phase(),
                            i.stepKey(),
                            i.localization(),
                            i.dependsOnItemId(),
                            i.dependsOnItemIds(),
                            i.freshness()));
        }
        long total = projected.stream().filter(ChecklistDtos.View::required).count(),
                done = projected.stream().filter(i -> i.required() && i.completed()).count();
        long docTotal =
                old.items().stream().filter(i -> i.required() && i.documentRequired()).count();
        var date =
                c.getPlannedSubmissionOn() != null
                                && c.getPlannedSubmissionOn().isAfter(LocalDate.now(clock))
                        ? c.getPlannedSubmissionOn()
                        : LocalDate.now(clock);
        long reviewed =
                old.items().stream()
                        .filter(
                                i ->
                                        i.required()
                                                && i.documentRequired()
                                                && current.stream()
                                                        .anyMatch(
                                                                d ->
                                                                        d.getChecklistItem()
                                                                                        .getId()
                                                                                        .equals(
                                                                                                i
                                                                                                        .id())
                                                                                && d.isValidOn(
                                                                                        date)))
                        .count();
        int self = total == 0 ? 0 : (int) (100 * done / total),
                expert = docTotal == 0 ? 0 : (int) (100 * reviewed / docTotal);
        return new View(
                new CaseDtos.View(
                        old.id(),
                        old.title(),
                        old.countryCode(),
                        old.status(),
                        old.templateVersion(),
                        old.version(),
                        self,
                        projected,
                        old.plannedSubmissionOn(),
                        old.intake(),
                        old.targetSubmissionDate(),
                        old.routeLocalization()),
                self,
                expert);
    }

    public void checkDependencies(ChecklistItem i) {
        if (view(i.getRelocationCase()).relocationCase().items().stream()
                .anyMatch(v -> v.id().equals(i.getId()) && !v.unmetDependencyPositions().isEmpty()))
            throw new ApplicationException(ErrorCode.CONFLICT);
    }

    @Transactional
    public View complete(UUID owner, UUID caseId, UUID itemId, ChecklistDtos.Update w) {
        var i =
                items.findOwnedForUpdate(itemId, owner)
                        .filter(v -> v.getRelocationCase().getId().equals(caseId))
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (i.getRelocationCase().getStatus() != CaseStatus.ACTIVE
                || i.isDocumentRequired()
                || !Objects.equals(i.getVersion(), w.version()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (w.completed()) checkDependencies(i);
        i.setManuallyCompleted(w.completed());
        items.flush();
        return view(i.getRelocationCase());
    }
}
