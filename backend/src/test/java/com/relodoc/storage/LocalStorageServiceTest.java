package com.relodoc.storage;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.common.exception.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class LocalStorageServiceTest {
    @TempDir Path temp;

    LocalStorageService storage(long limit) throws Exception {
        return new LocalStorageService(
                new StorageProperties(temp, limit), new FileValidationService());
    }

    @Test
    void roundTripAndIdempotentDelete() throws Exception {
        var s = storage(1024);
        byte[] bytes = "%PDF-1.4\n%%EOF".getBytes();
        var f = s.store(new ByteArrayInputStream(bytes), "application/pdf");
        try (var in = s.open(f.key())) {
            assertThat(in.readAllBytes()).isEqualTo(bytes);
        }
        assertThat(f.size()).isEqualTo(bytes.length);
        assertThat(f.sha256())
                .isEqualTo(
                        HexFormat.of()
                                .formatHex(
                                        java.security.MessageDigest.getInstance("SHA-256")
                                                .digest(bytes)));
        s.delete(f.key());
        s.delete(f.key());
        assertThatThrownBy(() -> s.open(f.key()))
                .isInstanceOf(java.nio.file.NoSuchFileException.class);
    }

    @Test
    void excessiveStreamLeavesNoStagingFile() throws Exception {
        var s = storage(4);
        assertThatThrownBy(() -> s.store(new ByteArrayInputStream(new byte[5]), null))
                .isInstanceOf(ApplicationException.class);
        try (var files = Files.list(temp.resolve(".staging"))) {
            assertThat(files.count()).isZero();
        }
    }

    @Test
    void traversalCannotReadOutsideRoot() throws Exception {
        var s = storage(1024);
        assertThatThrownBy(() -> s.open("../secret")).isInstanceOf(IOException.class);
    }

    @Test
    void emptyFileRejected() throws Exception {
        assertThatThrownBy(() -> storage(1024).store(new ByteArrayInputStream(new byte[0]), null))
                .isInstanceOf(ApplicationException.class);
    }
}
