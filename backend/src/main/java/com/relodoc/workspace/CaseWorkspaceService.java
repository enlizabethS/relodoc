package com.relodoc.workspace;

import com.relodoc.cases.*;
import com.relodoc.checklist.*;
import com.relodoc.common.exception.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Service
@Transactional
public class CaseWorkspaceService {
    private final RelocationCaseRepository cases;
    private final ChecklistItemRepository items;
    private final Clock clock;

    public CaseWorkspaceService(
            RelocationCaseRepository c, ChecklistItemRepository i, Clock clock) {
        cases = c;
        items = i;
        this.clock = clock;
    }

    private RelocationCase owned(UUID owner, UUID id, boolean write) {
        var c =
                (write ? cases.findOwnedForUpdate(id, owner) : cases.findByIdAndOwnerId(id, owner))
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (write && c.getStatus() != CaseStatus.ACTIVE)
            throw new ApplicationException(ErrorCode.CONFLICT);
        return c;
    }

    @Transactional(readOnly = true)
    public WorkspaceDtos.View get(UUID owner, UUID id) {
        return view(owned(owner, id, false));
    }

    public WorkspaceDtos.View view(RelocationCase c) {
        return new WorkspaceDtos.View(
                c.getPlannedArrivalDate(),
                c.getPlannedMoveInDate(),
                c.getVersion(),
                c.getMembers().stream()
                        .map(
                                m ->
                                        new WorkspaceDtos.Member(
                                                m.getId(),
                                                m.getRole(),
                                                m.getDisplayName(),
                                                m.getRemovedAt()))
                        .toList(),
                c.getItems().stream().map(CaseWorkspaceService::legalization).toList(),
                CaseTimeline.create(c, LocalDate.now(clock)));
    }

    public static WorkspaceDtos.Legalization legalization(ChecklistItem i) {
        return new WorkspaceDtos.Legalization(
                i.getId(),
                i.getMember() == null ? null : i.getMember().getId(),
                i.isRequiresApostille(),
                i.isApostilleDone(),
                i.isRequiresTranslation(),
                i.getTranslationHintRu(),
                i.getTranslationHintEn(),
                i.isTranslationDone(),
                i.getVersion());
    }

    public WorkspaceDtos.View dates(UUID owner, UUID id, WorkspaceDtos.Dates w) {
        var c = owned(owner, id, true);
        if (!Objects.equals(c.getVersion(), w.version()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        validateDate(w.plannedArrivalDate());
        validateDate(w.plannedMoveInDate());
        if (w.plannedArrivalDate() != null
                && w.plannedMoveInDate() != null
                && w.plannedMoveInDate().isBefore(w.plannedArrivalDate()))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        c.setTravelDates(w.plannedArrivalDate(), w.plannedMoveInDate());
        cases.flush();
        return view(c);
    }

    private void validateDate(LocalDate date) {
        if (date != null && (date.getYear() < 1900 || date.getYear() > 2100))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
    }

    public WorkspaceDtos.View add(UUID owner, UUID id, WorkspaceDtos.MemberCreate w) {
        var c = owned(owner, id, true);
        if (w.role() == CaseMember.Role.PRIMARY
                || c.getMembers().stream().filter(m -> m.getRemovedAt() == null).count() >= 10
                || c.getMembers().size() >= 30) throw new ApplicationException(ErrorCode.CONFLICT);
        var m = new CaseMember(c, w.role(), w.displayName());
        c.addFamilyMember(m);
        cases.flush();
        return view(c);
    }

    public WorkspaceDtos.View remove(UUID owner, UUID id, UUID memberId) {
        var c = owned(owner, id, true);
        var m =
                c.getMembers().stream()
                        .filter(v -> v.getId().equals(memberId))
                        .findFirst()
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (m.getRole() == CaseMember.Role.PRIMARY)
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (m.getRemovedAt() == null) {
            m.remove(clock.instant());
            for (var item : c.getItems())
                if (item.getMember() != null && item.getMember().getId().equals(memberId))
                    item.makeOptionalPlanning();
        }
        cases.flush();
        return view(c);
    }

    public WorkspaceDtos.Legalization mark(
            UUID owner, UUID id, WorkspaceDtos.LegalizationUpdate w) {
        var i =
                items.findOwnedForUpdate(id, owner)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (i.getRelocationCase().getStatus() != CaseStatus.ACTIVE
                || !Objects.equals(i.getVersion(), w.version())
                || i.getMember() != null && i.getMember().getRemovedAt() != null)
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (w.apostilleDone() && !i.isRequiresApostille()
                || w.translationDone() && !i.isRequiresTranslation())
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        i.markLegalization(w.apostilleDone(), w.translationDone());
        items.flush();
        return legalization(i);
    }
}
