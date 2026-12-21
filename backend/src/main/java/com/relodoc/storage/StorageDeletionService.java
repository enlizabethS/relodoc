package com.relodoc.storage;

import com.relodoc.document.Document;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Clock;

@Service
public class StorageDeletionService {
    private final StorageDeletionTaskRepository tasks;
    private final StorageService storage;
    private final Clock clock;

    public StorageDeletionService(StorageDeletionTaskRepository t, StorageService s, Clock c) {
        tasks = t;
        storage = s;
        clock = c;
    }

    @Transactional
    public void enqueue(Document d, String key) {
        if (!tasks.existsByStorageKey(key))
            tasks.save(new StorageDeletionTask(d, key, clock.instant()));
    }

    @Transactional
    public void process() {
        for (var task : tasks.findDueForUpdate(clock.instant(), 20)) {
            try {
                storage.delete(task.getStorageKey());
                tasks.delete(task);
            } catch (IOException e) {
                task.retryAfterFailure(clock.instant(), e.getClass().getSimpleName());
            }
        }
    }
}
