package com.relodoc.storage;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.common.exception.*;

import org.junit.jupiter.api.*;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class StorageCleanupJobTest {
    @Test
    void failureIsRetainedAndSuccessfulRetryRemovesTask() throws Exception {
        var repo = mock(StorageDeletionTaskRepository.class);
        var storage = mock(StorageService.class);
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var task = new StorageDeletionTask(null, "key", now);
        when(repo.findDueForUpdate(any(), eq(20))).thenReturn(List.of(task));
        doThrow(new IOException("disk unavailable")).doNothing().when(storage).delete("key");
        var service = new StorageDeletionService(repo, storage, Clock.fixed(now, ZoneOffset.UTC));
        var job = new StorageCleanupJob(service);
        job.cleanup();
        assertThat(task.getAttempts()).isEqualTo(1);
        assertThat(task.getNextAttemptAt()).isAfter(now);
        verify(repo, never()).delete(any());
        job.cleanup();
        verify(repo).delete(task);
    }
}
