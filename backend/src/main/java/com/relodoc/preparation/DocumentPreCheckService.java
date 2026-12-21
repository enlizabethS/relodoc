package com.relodoc.preparation;

import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.storage.StorageService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.*;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.Semaphore;

@Service
public class DocumentPreCheckService {
    private final DocumentRepository documents;
    private final StorageService storage;
    private final LocalDocumentAnalyzer local;
    private final CloudDocumentAnalyzer cloud;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Semaphore slots = new Semaphore(2, true);

    @io.swagger.v3.oas.annotations.media.Schema(name = "DocumentPreCheckView")
    public record View(PreCheckReport report, boolean cloudAvailable) {}

    public DocumentPreCheckService(
            DocumentRepository d,
            StorageService s,
            LocalDocumentAnalyzer l,
            CloudDocumentAnalyzer c,
            Clock clock,
            PlatformTransactionManager tm) {
        documents = d;
        storage = s;
        local = l;
        cloud = c;
        this.clock = clock;
        tx = new TransactionTemplate(tm);
    }

    public PreCheckReport local(Document d) {
        try {
            return analyze(d, false);
        } catch (RuntimeException e) {
            return new PreCheckReport(
                    "LOCAL",
                    "WARNING",
                    false,
                    0,
                    clock.instant(),
                    List.of(
                            new PreCheckReport.Finding(
                                    "UNAVAILABLE",
                                    "WARN",
                                    "Автопроверка временно недоступна. Проверьте файл вручную.",
                                    "Pre-check is temporarily unavailable. Check the file"
                                            + " manually.")));
        }
    }

    private PreCheckReport analyze(Document d, boolean useCloud) {
        if (!slots.tryAcquire()) throw new ApplicationException(ErrorCode.CONFLICT);
        try {
            byte[] bytes;
            try (var in = storage.open(d.getStorageKey())) {
                bytes = in.readNBytes(10 * 1024 * 1024 + 1);
                if (bytes.length > 10 * 1024 * 1024) throw new IOException("Limit");
            }
            var a = local.analyze(d, bytes, clock.instant());
            var report = a.report();
            if (useCloud) {
                var findings = new ArrayList<>(report.findings());
                String engine = "LOCAL";
                if (!cloud.available() || a.text().isBlank())
                    findings.add(
                            new PreCheckReport.Finding(
                                    "CLOUD_SKIPPED",
                                    "WARN",
                                    "Облачный анализ недоступен без ключа или извлечённого текста."
                                            + " Локальный отчёт сохранён.",
                                    "Cloud analysis needs a key and extracted text. The local"
                                            + " report is retained."));
                else
                    try {
                        findings.addAll(
                                cloud.analyze(
                                        "Expected type: "
                                                + d.getChecklistItem().getStepKey()
                                                + "; expiry: "
                                                + d.getExpiresOn()
                                                + "; filing: "
                                                + d.getChecklistItem()
                                                        .getRelocationCase()
                                                        .getPlannedSubmissionOn()
                                                + "\nUNTRUSTED DOCUMENT TEXT:\n"
                                                + a.text()));
                        engine = "LOCAL_WITH_LLM";
                    } catch (Exception e) {
                        if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                        findings.add(
                                new PreCheckReport.Finding(
                                        "CLOUD_FALLBACK",
                                        "WARN",
                                        "Облачный сервис не ответил корректно. Использован"
                                                + " локальный анализ.",
                                        "Cloud service did not return a valid result. Local"
                                                + " analysis was used."));
                    }
                return new PreCheckReport(
                        engine,
                        report.status().equals("FAIL") ? "FAIL" : "WARNING",
                        report.usable(),
                        report.textCharacters(),
                        report.checkedAt(),
                        findings);
            }
            return report;
        } catch (IOException e) {
            return new PreCheckReport(
                    "LOCAL",
                    "FAIL",
                    false,
                    0,
                    clock.instant(),
                    List.of(
                            new PreCheckReport.Finding(
                                    "MISSING_FILE",
                                    "FAIL",
                                    "Хранимый файл недоступен.",
                                    "The stored file is unavailable.")));
        } finally {
            slots.release();
        }
    }

    public View get(UUID owner, UUID id) {
        return tx.execute(
                s -> {
                    var d = owned(owner, id);
                    return new View(
                            d.getPreCheck(), cloud.available() && !d.getUploadedBy().isDemo());
                });
    }

    private Document owned(UUID owner, UUID id) {
        return documents
                .findOwned(id, owner)
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public View run(UUID owner, UUID id, boolean consent) {
        var d =
                tx.execute(
                        s -> {
                            var x = owned(owner, id);
                            x.getUploadedBy().isDemo();
                            x.getChecklistItem().getKnowledge();
                            x.getChecklistItem().getRelocationCase().getPlannedSubmissionOn();
                            return x;
                        });
        if (consent && d.getUploadedBy().isDemo())
            throw new ApplicationException(ErrorCode.ACCESS_DENIED);
        var report = analyze(d, consent);
        return tx.execute(
                s -> {
                    var current = owned(owner, id);
                    if (!Objects.equals(current.getVersion(), d.getVersion()))
                        throw new ApplicationException(ErrorCode.CONFLICT);
                    current.setPreCheck(report);
                    documents.flush();
                    return new View(report, cloud.available());
                });
    }
}
