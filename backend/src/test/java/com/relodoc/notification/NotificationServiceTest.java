package com.relodoc.notification;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.cases.RelocationCase;
import com.relodoc.checklist.ChecklistItem;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.user.User;

import org.junit.jupiter.api.*;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class NotificationServiceTest {
    @Test
    void statusEventUsesDocumentVersionAndOwner() {
        var repo = mock(NotificationRepository.class);
        var d = mock(Document.class);
        var item = mock(ChecklistItem.class);
        var c = mock(RelocationCase.class);
        var owner = mock(User.class);
        when(d.getChecklistItem()).thenReturn(item);
        when(item.getRelocationCase()).thenReturn(c);
        when(c.getOwner()).thenReturn(owner);
        when(d.getStatus()).thenReturn(DocumentStatus.REJECTED);
        when(d.getVersion()).thenReturn(2L);
        new NotificationService(repo, Clock.systemUTC()).status(d);
        verify(repo)
                .save(
                        argThat(
                                n ->
                                        n.getKind() == NotificationKind.DOCUMENT_REJECTED
                                                && n.getUser() == owner
                                                && n.getDocumentVersion() == 2
                                                && n.getExpiresOn() == null));
    }

    @Test
    void foreignNotificationIsNotReadable() {
        var repo = mock(NotificationRepository.class);
        UUID user = UUID.randomUUID(), id = UUID.randomUUID();
        when(repo.findVisibleOwned(id, user)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> new NotificationService(repo, Clock.systemUTC()).read(user, id))
                .isInstanceOf(ApplicationException.class);
        verify(repo, never()).save(any());
    }
}
