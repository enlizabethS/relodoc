package com.relodoc.dashboard;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.cases.*;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.notification.NotificationRepository;

import org.junit.jupiter.api.*;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class DashboardServiceTest {
    @Test
    void emptyWorkspaceHasZeroCountsAndOwnUnreadTotal() {
        var cases = mock(RelocationCaseRepository.class);
        var notifications = mock(NotificationRepository.class);
        UUID uid = UUID.randomUUID();
        when(cases.findByOwnerIdAndStatus(uid, CaseStatus.ACTIVE)).thenReturn(List.of());
        when(notifications.countVisibleUnread(uid)).thenReturn(3L);
        var s =
                new DashboardService(
                        cases,
                        mock(CaseMapper.class),
                        mock(DocumentRepository.class),
                        mock(DocumentMapper.class),
                        notifications,
                        Clock.systemUTC());
        var view = s.get(uid);
        assertThat(view.cases()).isEmpty();
        assertThat(view.documentCounts().values()).allMatch(n -> n == 0);
        assertThat(view.unreadNotifications()).isEqualTo(3);
    }
}
