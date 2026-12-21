package com.relodoc.storage;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StorageCleanupJob {
    private final StorageDeletionService service;

    public StorageCleanupJob(StorageDeletionService s) {
        service = s;
    }

    @Scheduled(fixedDelayString = "${app.storage.cleanup-delay:PT1M}")
    public void cleanup() {
        service.process();
    }
}
