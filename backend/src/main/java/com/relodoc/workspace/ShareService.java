package com.relodoc.workspace;

import com.relodoc.cases.*;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.storage.StorageService;

import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.security.*;
import java.time.*;
import java.util.*;

@Service
@Transactional
public class ShareService {
    private final CaseShareRepository shares;
    private final RelocationCaseRepository cases;
    private final CaseMapper mapper;
    private final CaseWorkspaceService workspace;
    private final DocumentRepository documents;
    private final DocumentMapper documentMapper;
    private final StorageService storage;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.preparation.PreparationService preparation;

    private final SecureRandom random = new SecureRandom();

    public ShareService(
            CaseShareRepository shares,
            RelocationCaseRepository cases,
            CaseMapper mapper,
            CaseWorkspaceService workspace,
            DocumentRepository documents,
            DocumentMapper documentMapper,
            StorageService storage,
            Clock clock) {
        this.shares = shares;
        this.cases = cases;
        this.mapper = mapper;
        this.workspace = workspace;
        this.documents = documents;
        this.documentMapper = documentMapper;
        this.storage = storage;
        this.clock = clock;
    }

    private RelocationCase owned(UUID owner, UUID id) {
        return cases.findOwnedForUpdate(id, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public ShareDtos.Created create(UUID owner, UUID id, ShareDtos.Create w) {
        var c = owned(owner, id);
        if (c.getStatus() != CaseStatus.ACTIVE) throw new ApplicationException(ErrorCode.CONFLICT);
        Instant now = clock.instant();
        var links = shares.findByRelocationCaseIdOrderByCreatedAtDesc(id);
        if (links.size() >= 100
                || links.stream()
                                .filter(
                                        s ->
                                                s.getRevokedAt() == null
                                                        && s.getExpiresAt().isAfter(now))
                                .count()
                        >= 10) throw new ApplicationException(ErrorCode.CONFLICT);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = now.plus(Duration.ofHours(w.hours()));
        if (c.getOwner().getDemoExpiresAt() != null
                && c.getOwner().getDemoExpiresAt().isBefore(expires))
            expires = c.getOwner().getDemoExpiresAt();
        var share = shares.saveAndFlush(new CaseShare(c, hash(token), expires));
        return new ShareDtos.Created(link(share), token);
    }

    public List<ShareDtos.Link> list(UUID owner, UUID id) {
        owned(owner, id);
        return shares.findByRelocationCaseIdOrderByCreatedAtDesc(id).stream()
                .map(ShareService::link)
                .toList();
    }

    public void revoke(UUID owner, UUID id, UUID shareId) {
        owned(owner, id);
        var s =
                shares.findById(shareId)
                        .filter(v -> v.getRelocationCase().getId().equals(id))
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        s.revoke(clock.instant());
    }

    private static ShareDtos.Link link(CaseShare s) {
        return new ShareDtos.Link(s.getId(), s.getCreatedAt(), s.getExpiresAt(), s.getRevokedAt());
    }

    public static String hash(String token) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(
                                            token.getBytes(
                                                    java.nio.charset.StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private CaseShare authorized(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}"))
            throw new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND);
        var s =
                shares.findByTokenHash(hash(token))
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (s.getRevokedAt() != null
                || !s.getExpiresAt().isAfter(clock.instant())
                || !s.getRelocationCase().getOwner().isEnabled())
            throw new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND);
        return s;
    }

    @Transactional(readOnly = true)
    public ShareDtos.Shared read(String token) {
        var s = authorized(token);
        var c = s.getRelocationCase();
        var files =
                DocumentVersions.current(
                                documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(
                                        c.getId()))
                        .stream()
                        .map(
                                d -> {
                                    var view = documentMapper.view(d);
                                    return new ShareDtos.File(
                                            d.getId(),
                                            d.getChecklistItem().getId(),
                                            d.getOriginalFilename(),
                                            d.getContentType(),
                                            d.getSizeBytes(),
                                            d.getStatus(),
                                            d.getUploadRevision(),
                                            d.getExpiresOn(),
                                            view.reviews().stream()
                                                    .map(
                                                            v ->
                                                                    new ShareDtos.Review(
                                                                            v.decision(),
                                                                            v.comment(),
                                                                            v.createdAt()))
                                                    .toList());
                                })
                        .toList();
        var progress = preparation.view(c);
        return new ShareDtos.Shared(
                progress.relocationCase(),
                workspace.view(c),
                files,
                s.getExpiresAt(),
                progress.selfPreparedPercent(),
                progress.expertReviewedPercent());
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Download content(String token, UUID id) throws IOException {
        var c = authorized(token).getRelocationCase();
        var current =
                DocumentVersions.current(
                        documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(c.getId()));
        var d =
                current.stream()
                        .filter(v -> v.getId().equals(id))
                        .findFirst()
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        return new DocumentDtos.Download(
                new InputStreamResource(storage.open(d.getStorageKey())),
                d.getOriginalFilename(),
                d.getContentType(),
                d.getSizeBytes());
    }
}
