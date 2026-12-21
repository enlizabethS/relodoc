package com.relodoc.checklist;

import com.relodoc.cases.CaseStatus;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class ChecklistService {
    private final ChecklistItemRepository repo;

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.cases.CaseMapper caseMapper;

    public ChecklistService(ChecklistItemRepository r) {
        repo = r;
    }

    public ChecklistDtos.View update(UUID owner, UUID id, ChecklistDtos.Update w) {
        var i =
                repo.findOwned(id, owner)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (i.getRelocationCase().getStatus() != CaseStatus.ACTIVE
                || i.isDocumentRequired()
                || !Objects.equals(i.getVersion(), w.version()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (w.completed()
                && !i.getKnowledge().dependsOnPositions().isEmpty()
                && caseMapper.view(i.getRelocationCase()).items().stream()
                        .anyMatch(
                                v ->
                                        i.getKnowledge().dependsOnPositions().contains(v.position())
                                                && !v.completed()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        i.setManuallyCompleted(w.completed());
        repo.flush();
        return caseMapper.view(i.getRelocationCase()).items().stream()
                .filter(v -> v.id().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
