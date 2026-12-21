package com.relodoc.document;

import com.relodoc.cases.CaseStatus;
import com.relodoc.checklist.ChecklistItem;
import com.relodoc.checklist.ChecklistItemRepository;
import com.relodoc.common.dto.PageResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.notification.NotificationService;
import com.relodoc.storage.StorageDeletionService;
import com.relodoc.storage.StorageService;
import com.relodoc.storage.StoredFile;
import com.relodoc.user.UserRepository;

import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Service
public class DocumentService {
    private final DocumentRepository repo;
    private final ChecklistItemRepository items;
    private final UserRepository users;
    private final DocumentReviewRepository reviews;
    private final DocumentMapper mapper;
    private final StorageService storage;
    private final StorageDeletionService deletion;
    private final NotificationService notifications;
    private final Clock clock;
    private final TransactionTemplate tx;

    public DocumentService(
            DocumentRepository r,
            ChecklistItemRepository i,
            UserRepository u,
            DocumentReviewRepository rv,
            DocumentMapper m,
            StorageService s,
            StorageDeletionService d,
            NotificationService n,
            Clock clock,
            PlatformTransactionManager tm) {
        repo = r;
        items = i;
        users = u;
        reviews = rv;
        mapper = m;
        storage = s;
        deletion = d;
        notifications = n;
        this.clock = clock;
        tx = new TransactionTemplate(tm);
    }

    private ChecklistItem ownedItem(UUID owner, UUID id) {
        var item =
                items.findOwned(id, owner)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (item.getRelocationCase().getStatus() != CaseStatus.ACTIVE)
            throw new ApplicationException(ErrorCode.CONFLICT);
        return item;
    }

    private Document owned(UUID owner, UUID id) {
        return repo.findOwned(id, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private Document lock(UUID owner, UUID id, boolean admin) {
        var d =
                repo.findLiveForUpdate(id)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!admin && !d.getChecklistItem().getRelocationCase().getOwner().getId().equals(owner))
            throw new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND);
        if (d.getChecklistItem().getRelocationCase().getStatus() != CaseStatus.ACTIVE)
            throw new ApplicationException(ErrorCode.CONFLICT);
        return d;
    }

    public DocumentDtos.View upload(UUID owner, UUID itemId, MultipartFile file, LocalDate expiry)
            throws IOException {
        return upload(owner, itemId, file, expiry, null);
    }

    public DocumentDtos.View upload(
            UUID owner, UUID itemId, MultipartFile file, LocalDate expiry, LocalDate issuedOn)
            throws IOException {
        return uploadWithPolicy(owner, itemId, file, expiry, issuedOn, false);
    }

    public DocumentDtos.View uploadPrepared(
            UUID owner, UUID itemId, MultipartFile file, LocalDate expiry, LocalDate issuedOn)
            throws IOException {
        return uploadWithPolicy(owner, itemId, file, expiry, issuedOn, true);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.relodoc.preparation.PreparationService preparation;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.relodoc.preparation.DocumentPreCheckService preChecks;

    private DocumentDtos.View uploadWithPolicy(
            UUID owner,
            UUID itemId,
            MultipartFile file,
            LocalDate expiry,
            LocalDate issuedOn,
            boolean selfService)
            throws IOException {
        if (issuedOn != null && issuedOn.isAfter(java.time.LocalDate.now(clock)))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        tx.executeWithoutResult(
                status -> {
                    checkDemoQuota(owner, file.getSize());
                    var i = ownedItem(owner, itemId);
                    if (selfService) preparation.checkDependencies(i);
                    else checkDependencies(i);
                    if (!i.isDocumentRequired()
                            || i.isExpiryRequired() && effectiveExpiry(i, expiry, issuedOn) == null)
                        throw new ApplicationException(ErrorCode.INVALID_REQUEST);
                });
        StoredFile stored;
        try (var in = file.getInputStream()) {
            stored = storage.store(in, file.getContentType());
        }
        try {
            return tx.execute(
                    status -> {
                        checkDemoQuota(owner, file.getSize());
                        var i =
                                items.findOwnedForUpdate(itemId, owner)
                                        .orElseThrow(
                                                () ->
                                                        new ApplicationException(
                                                                ErrorCode.RESOURCE_NOT_FOUND));
                        if (i.getRelocationCase().getStatus() != CaseStatus.ACTIVE)
                            throw new ApplicationException(ErrorCode.CONFLICT);
                        if (selfService) preparation.checkDependencies(i);
                        else checkDependencies(i);
                        var d =
                                new Document(
                                        i,
                                        users.getReferenceById(owner),
                                        stored.key(),
                                        safeName(file.getOriginalFilename()),
                                        stored.contentType(),
                                        stored.size(),
                                        stored.sha256(),
                                        effectiveExpiry(i, expiry, issuedOn));
                        d.assignUploadRevision(i.nextDocumentRevision());
                        d.setIssuedOn(issuedOn);
                        if (preChecks != null) d.setPreCheck(preChecks.local(d));
                        return mapper.view(repo.saveAndFlush(d));
                    });
        } catch (RuntimeException e) {
            try {
                storage.delete(stored.key());
            } catch (IOException failure) {
                try {
                    deletion.enqueue(null, stored.key());
                } catch (RuntimeException unavailable) {
                    org.slf4j.LoggerFactory.getLogger(getClass())
                            .warn("Upload compensation deferred to reconciliation");
                }
            }
            throw e;
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.cases.CaseMapper caseMapper;

    private void checkDependencies(com.relodoc.checklist.ChecklistItem item) {
        if (item.getRelocationCase().getIntake() == null) return;
        if (caseMapper.view(item.getRelocationCase()).items().stream()
                .anyMatch(
                        v ->
                                v.id().equals(item.getId())
                                        && !v.unmetDependencyPositions().isEmpty()))
            throw new ApplicationException(ErrorCode.CONFLICT);
    }

    private void checkDemoQuota(UUID owner, long incoming) {
        var u = users.findById(owner).orElse(null);
        if (u != null && u.isDemo()) {
            users.findByIdForUpdate(owner)
                    .orElseThrow(() -> new ApplicationException(ErrorCode.ACCESS_DENIED));
            if (repo.liveCount(owner) >= 20 || repo.liveBytes(owner) + incoming > 25L * 1024 * 1024)
                throw new ApplicationException(ErrorCode.CONFLICT);
        }
    }

    private LocalDate effectiveExpiry(
            com.relodoc.checklist.ChecklistItem item, LocalDate supplied, LocalDate issued) {
        if (issued == null) return supplied;
        var knowledge = item.getKnowledge();
        LocalDate computed =
                knowledge.validityDays() != null
                        ? issued.plusDays(knowledge.validityDays())
                        : knowledge.validityMonths() != null
                                ? issued.plusMonths(knowledge.validityMonths())
                                : null;
        if (computed == null) return supplied;
        return supplied != null && supplied.isBefore(computed) ? supplied : computed;
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentDtos.View> history(UUID owner, UUID itemId, int page, int size) {
        items.findOwned(itemId, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        return PageResponse.from(
                repo.findByChecklistItemIdAndDeletedAtIsNullOrderByUploadRevisionDesc(
                                itemId, PageResponse.request(page, size))
                        .map(mapper::view));
    }

    private void checkLatest(Document d) {
        if (repo.existsByChecklistItemIdAndUploadRevisionGreaterThanAndDeletedAtIsNull(
                d.getChecklistItem().getId(), d.getUploadRevision()))
            throw new ApplicationException(ErrorCode.CONFLICT);
    }

    private String safeName(String name) {
        String n = name == null ? "document" : name.replace((char) 92, '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_").strip();
        if (n.isBlank()) n = "document";
        return n.substring(0, Math.min(n.length(), 255));
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentDtos.View> list(
            UUID owner, UUID caseId, DocumentStatus status, int page, int size) {
        return PageResponse.from(
                repo.searchOwned(owner, caseId, status, PageResponse.request(page, size))
                        .map(mapper::view));
    }

    @Transactional(readOnly = true)
    public DocumentDtos.View get(UUID owner, UUID id) {
        return mapper.view(owned(owner, id));
    }

    @Transactional
    public DocumentDtos.View submit(UUID owner, UUID id) {
        var d = lock(owner, id, false);
        checkLatest(d);
        if (d.getStatus() != DocumentStatus.DRAFT)
            throw new ApplicationException(ErrorCode.CONFLICT);
        d.submit();
        repo.flush();
        notifications.status(d);
        return mapper.view(d);
    }

    @Transactional
    public void delete(UUID owner, UUID id) {
        var d = lock(owner, id, false);
        d.softDelete(clock.instant());
        deletion.enqueue(d, d.getStorageKey());
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentDtos.View> queue(int page, int size) {
        return PageResponse.from(
                repo.findReviewQueue(PageResponse.request(page, size)).map(mapper::view));
    }

    @Transactional(readOnly = true)
    public com.relodoc.common.dto.PageResponse<DocumentDtos.View> scopedQueue(
            UUID group, int page, int size) {
        return com.relodoc.common.dto.PageResponse.from(
                repo.findScopedReviewQueue(
                                group, com.relodoc.common.dto.PageResponse.request(page, size))
                        .map(mapper::view));
    }

    @Transactional
    public DocumentDtos.View review(UUID admin, UUID id, DocumentDtos.Review w) {
        var d = lock(admin, id, true);
        checkLatest(d);
        if (d.getUploadedBy().getId().equals(admin))
            throw new ApplicationException(ErrorCode.ACCESS_DENIED);
        if (d.getStatus() != DocumentStatus.UNDER_REVIEW
                || !Objects.equals(w.version(), d.getVersion()))
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (w.decision() == ReviewDecision.REJECTED
                        && (w.comment() == null || w.comment().isBlank())
                || w.decision() == ReviewDecision.APPROVED
                        && d.getExpiresOn() != null
                        && d.getExpiresOn().isBefore(LocalDate.now(clock)))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        d.review(w.decision());
        repo.flush();
        reviews.saveAndFlush(
                new DocumentReview(
                        d,
                        users.getReferenceById(admin),
                        w.decision(),
                        w.comment(),
                        d.getVersion(),
                        clock.instant()));
        notifications.status(d);
        return mapper.view(d);
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Download content(UUID actor, UUID id, boolean admin) throws IOException {
        Document d;
        if (admin) {
            d =
                    repo.findById(id)
                            .filter(
                                    x ->
                                            x.getDeletedAt() == null
                                                    && x.getStatus() != DocumentStatus.DRAFT)
                            .orElseThrow(
                                    () -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        } else d = owned(actor, id);
        try {
            return new DocumentDtos.Download(
                    new InputStreamResource(storage.open(d.getStorageKey())),
                    d.getOriginalFilename(),
                    d.getContentType(),
                    d.getSizeBytes());
        } catch (java.nio.file.NoSuchFileException e) {
            throw new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND);
        }
    }
}
