package com.relodoc.storage;

import com.relodoc.document.DocumentRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Clock;

@Component
public class StorageReconciliationJob {
    private final StorageService storage;
    private final StorageDeletionService deletion;
    private final DocumentRepository documents;
    private final Clock clock;

    public StorageReconciliationJob(
            StorageService s, StorageDeletionService d, DocumentRepository r, Clock c) {
        storage = s;
        deletion = d;
        documents = r;
        clock = c;
    }

    @Scheduled(fixedDelayString = "${app.storage.reconciliation-delay:PT1H}")
    public void reconcile() throws IOException {
        for (String key : storage.oldKeys(clock.instant().minus(java.time.Duration.ofHours(24)))) {
            if (key.startsWith(".staging/")) {
                storage.delete(key);
            } else if (key.startsWith("documents/")
                    && !documents.existsByStorageKeyAndDeletedAtIsNull(key)) {
                deletion.enqueue(null, key);
            }
        }
    }
}
