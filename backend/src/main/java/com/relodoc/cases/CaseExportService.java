package com.relodoc.cases;

import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.storage.StorageService;

import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;

@Service
@Transactional(readOnly = true)
public class CaseExportService {
    private final RelocationCaseRepository cases;
    private final CaseMapper mapper;
    private final DocumentRepository documents;
    private final DocumentMapper documentMapper;
    private final StorageService storage;
    private final Clock clock;
    private final Semaphore zipSlots = new Semaphore(2, true);

    public CaseExportService(
            RelocationCaseRepository cases,
            CaseMapper mapper,
            DocumentRepository documents,
            DocumentMapper documentMapper,
            StorageService storage,
            Clock clock) {
        this.cases = cases;
        this.mapper = mapper;
        this.documents = documents;
        this.documentMapper = documentMapper;
        this.storage = storage;
        this.clock = clock;
    }

    private RelocationCase owned(UUID owner, UUID id) {
        return cases.findByIdAndOwnerId(id, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private String language(String value) {
        if (!Set.of("ru", "en").contains(value))
            throw new ApplicationException(ErrorCode.INVALID_REQUEST);
        return value;
    }

    public DocumentDtos.Download inventory(UUID owner, UUID id, String lang) throws IOException {
        var c = owned(owner, id);
        var current =
                DocumentVersions.current(
                        documents.findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(id));
        byte[] bytes =
                InventoryPdf.create(
                        mapper.view(c),
                        current.stream().map(documentMapper::view).toList(),
                        language(lang),
                        LocalDate.now(clock));
        return new DocumentDtos.Download(
                new InputStreamResource(new ByteArrayInputStream(bytes)),
                "Relodoc_" + id + "_" + lang + ".pdf",
                "application/pdf",
                bytes.length);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.preparation.PreparationService preparation;

    public DocumentDtos.Download inventoryPrepared(UUID owner, UUID id, String lang)
            throws IOException {
        var c = owned(owner, id);
        byte[] bytes =
                InventoryPdf.create(
                        preparation.get(owner, id).relocationCase(),
                        DocumentVersions.current(
                                        documents
                                                .findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(
                                                        id))
                                .stream()
                                .map(documentMapper::view)
                                .toList(),
                        language(lang),
                        LocalDate.now(clock),
                        true);
        return new DocumentDtos.Download(
                new InputStreamResource(new ByteArrayInputStream(bytes)),
                "Relodoc_SelfPrepared_" + id + "_" + lang + ".pdf",
                "application/pdf",
                bytes.length);
    }

    public DocumentDtos.Download archivePrepared(UUID owner, UUID id) throws IOException {
        return archive(owner, id, true);
    }

    public DocumentDtos.Download archive(UUID owner, UUID id) throws IOException {
        return archive(owner, id, false);
    }

    private DocumentDtos.Download archive(UUID owner, UUID id, boolean selfPrepared)
            throws IOException {
        var c = owned(owner, id);
        LocalDate today = LocalDate.now(clock);
        LocalDate validOn =
                c.getPlannedSubmissionOn() != null && c.getPlannedSubmissionOn().isAfter(today)
                        ? c.getPlannedSubmissionOn()
                        : today;
        var copies =
                selfPrepared
                        ? preparation.preparedDocuments(c).stream()
                                .sorted(
                                        Comparator.comparingInt(
                                                d -> d.getChecklistItem().getPosition()))
                                .toList()
                        : DocumentVersions.current(
                                        documents
                                                .findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(
                                                        id))
                                .stream()
                                .filter(d -> d.isValidOn(validOn))
                                .sorted(
                                        Comparator.comparingInt(
                                                d -> d.getChecklistItem().getPosition()))
                                .toList();
        if (copies.isEmpty()
                || copies.size() > 100
                || copies.stream().mapToLong(Document::getSizeBytes).sum() > 25L * 1024 * 1024)
            throw new ApplicationException(ErrorCode.CONFLICT);
        if (!zipSlots.tryAcquire())
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "Export capacity reached");
        Path temp = null;
        try {
            temp = Files.createTempFile("relodoc-export-", ".zip");
            try (ZipOutputStream zip =
                    new ZipOutputStream(Files.newOutputStream(temp), StandardCharsets.UTF_8)) {
                for (var d : copies) {
                    String original = d.getOriginalFilename().replace('\\', '/');
                    original =
                            original.substring(original.lastIndexOf('/') + 1)
                                    .replaceAll("[^\\p{L}\\p{N}._-]", "_");
                    if (original.isBlank()) original = "document";
                    original = original.substring(0, Math.min(original.length(), 120));
                    String ext =
                            switch (d.getContentType()) {
                                case "application/pdf" -> ".pdf";
                                case "image/png" -> ".png";
                                default -> ".jpg";
                            };
                    if (!original.toLowerCase(Locale.ROOT).endsWith(ext)) original += ext;
                    String name =
                            String.format(
                                    Locale.ROOT,
                                    "%02d_v%d_%s",
                                    d.getChecklistItem().getPosition(),
                                    d.getUploadRevision(),
                                    original);
                    zip.putNextEntry(new ZipEntry(name));
                    try (InputStream input = storage.open(d.getStorageKey())) {
                        long copied = 0;
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            copied += count;
                            if (copied > d.getSizeBytes())
                                throw new IOException("Stored document size changed");
                            zip.write(buffer, 0, count);
                        }
                        if (copied != d.getSizeBytes())
                            throw new IOException("Stored document truncated");
                    }
                    zip.closeEntry();
                }
            }
            Path file = temp;
            long length = Files.size(file);
            AtomicBoolean closed = new AtomicBoolean();
            InputStream stream =
                    new FilterInputStream(Files.newInputStream(file)) {
                        @Override
                        public void close() throws IOException {
                            if (closed.compareAndSet(false, true)) {
                                try {
                                    super.close();
                                } finally {
                                    try {
                                        Files.deleteIfExists(file);
                                    } finally {
                                        zipSlots.release();
                                    }
                                }
                            }
                        }
                    };
            return new DocumentDtos.Download(
                    new InputStreamResource(stream),
                    "Relodoc_" + id + "_documents.zip",
                    "application/zip",
                    length);
        } catch (IOException | RuntimeException ex) {
            if (temp != null)
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException cleanup) {
                    ex.addSuppressed(cleanup);
                }
            zipSlots.release();
            throw ex;
        }
    }
}
