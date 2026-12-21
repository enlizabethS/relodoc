package com.relodoc.document;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.checklist.ChecklistItem;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

class DocumentVersionsTest {
    private Document document(UUID item, int revision) {
        var d = mock(Document.class);
        var i = mock(ChecklistItem.class);
        when(i.getId()).thenReturn(item);
        when(d.getChecklistItem()).thenReturn(i);
        when(d.getUploadRevision()).thenReturn(revision);
        return d;
    }

    @Test
    void onlyNewestLiveCopyPerItemIsCurrentRegardlessOfInputOrder() {
        UUID id = UUID.randomUUID();
        var v1 = document(id, 1);
        var v2 = document(id, 2);
        var other = document(UUID.randomUUID(), 1);
        assertThat(DocumentVersions.current(List.of(v2, v1, other))).containsExactly(v2, other);
    }

    @Test
    void explicitDeletionCanRevealAnOlderLiveCopy() {
        UUID id = UUID.randomUUID();
        var v1 = document(id, 1);
        var v2 = document(id, 2);
        when(v2.getDeletedAt()).thenReturn(Instant.now());
        assertThat(DocumentVersions.current(List.of(v1, v2))).containsExactly(v1);
    }
}
