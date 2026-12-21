package com.relodoc.cases;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.template.RequirementTemplateRepository;
import com.relodoc.template.TemplateItem;
import com.relodoc.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class RelocationCaseService {
    private final RelocationCaseRepository repo;
    private final RequirementTemplateRepository templates;
    private final UserRepository users;
    private final CaseMapper mapper;

    public RelocationCaseService(
            RelocationCaseRepository r,
            RequirementTemplateRepository t,
            UserRepository u,
            CaseMapper m) {
        repo = r;
        templates = t;
        users = u;
        mapper = m;
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseDtos.View> list(UUID owner, CaseStatus status, int page, int size) {
        return PageResponse.from(
                repo.findByOwnerIdAndStatus(owner, status, PageResponse.request(page, size))
                        .map(mapper::view));
    }

    @Transactional(readOnly = true)
    public CaseDtos.View get(UUID owner, UUID id) {
        return mapper.view(
                repo.findByIdAndOwnerId(id, owner)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND)));
    }

    public CaseDtos.View create(UUID owner, CaseDtos.Create w) {
        var t =
                templates
                        .findByIdForUpdate(w.templateId())
                        .filter(x -> x.isPublished() && x.getArchivedAt() == null)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (t.getItems().stream().noneMatch(TemplateItem::isRequired))
            throw new ApplicationException(ErrorCode.CONFLICT);
        var actor = users.getReferenceById(owner);
        if (actor.isDemo()) {
            users.findByIdForUpdate(owner)
                    .orElseThrow(() -> new ApplicationException(ErrorCode.ACCESS_DENIED));
            if (repo.countByOwnerId(owner) >= 3) throw new ApplicationException(ErrorCode.CONFLICT);
        }
        var relocationCase = new RelocationCase(actor, t, w.title());
        if (w.intake() != null || t.getItems().stream().anyMatch(i -> i.getStepKey() != null))
            relocationCase.configure(w.intake() == null ? CaseIntake.DEFAULT : w.intake());
        return mapper.view(repo.saveAndFlush(relocationCase));
    }

    public CaseDtos.View update(UUID owner, UUID id, CaseDtos.Update w) {
        var c =
                repo.findOwnedForUpdate(id, owner)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!Objects.equals(c.getVersion(), w.version()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        c.rename(w.title());
        c.setPlannedSubmissionOn(w.plannedSubmissionOn());
        c.setStatus(w.status());
        repo.flush();
        return mapper.view(c);
    }
}
