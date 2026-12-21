package com.relodoc.template;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.user.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class TemplateService {
    private final RequirementTemplateRepository repo;
    private final UserRepository users;
    private final TemplateMapper mapper;
    private final Clock clock;
    private final EntityManager em;

    public TemplateService(
            RequirementTemplateRepository r,
            UserRepository u,
            TemplateMapper m,
            Clock c,
            EntityManager em) {
        repo = r;
        users = u;
        mapper = m;
        clock = c;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public PageResponse<TemplateDtos.View> list(boolean admin, int page, int size) {
        var p = PageResponse.request(page, size);
        return PageResponse.from(
                (admin ? repo.findAll(p) : repo.findByPublishedTrueAndArchivedAtIsNull(p))
                        .map(mapper::view));
    }

    @Transactional(readOnly = true)
    public TemplateDtos.View get(UUID id, boolean admin) {
        return mapper.view(
                (admin ? repo.findById(id) : repo.findByIdAndPublishedTrueAndArchivedAtIsNull(id))
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND)));
    }

    public TemplateDtos.View save(UUID actor, UUID id, TemplateDtos.Write w) {
        String country = w.countryCode().toUpperCase(Locale.ROOT);
        if (!Set.of(Locale.getISOCountries()).contains(country)
                || w.items().stream().anyMatch(i -> i.expiryRequired() && !i.documentRequired())
                || w.published()
                        && (w.archived()
                                || w.items().stream().noneMatch(TemplateDtos.Item::required)))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        RequirementTemplate t;
        if (id == null) {
            t =
                    new RequirementTemplate(
                            country, w.title(), w.description(), users.getReferenceById(actor));
        } else {
            t =
                    repo.findByIdForUpdate(id)
                            .orElseThrow(
                                    () -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
            if (!Objects.equals(t.getVersion(), w.version())
                    || !country.equals(t.getCountryCode())
                    || t.getArchivedAt() != null)
                throw new ApplicationException(ErrorCode.CONFLICT);
            em.lock(t, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        }
        t.unpublish();
        t.update(w.title(), w.description());
        t.setLocalization(w.localization());
        List<TemplateItem> items = new ArrayList<>();
        int n = 1;
        for (var i : w.items())
            items.add(
                    new TemplateItem(
                            i.title(),
                            i.instructions(),
                            n++,
                            i.required(),
                            i.documentRequired(),
                            i.expiryRequired(),
                            i.knowledge(),
                            i.phase(),
                            i.stepKey(),
                            i.localization()));
        for (var item : items)
            for (int dependency : item.getKnowledge().dependsOnPositions())
                if (items.get(dependency - 1).getPhase() > item.getPhase())
                    throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        var keys = items.stream().map(TemplateItem::getStepKey).filter(Objects::nonNull).toList();
        if (keys.stream().distinct().count() != keys.size())
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        t.replaceItems(items);
        if (w.published()) t.publish();
        if (w.archived()) t.archive(clock.instant());
        repo.saveAndFlush(t);
        return mapper.view(t);
    }
}
