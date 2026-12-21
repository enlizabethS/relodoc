package com.relodoc.document;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.cases.*;
import com.relodoc.checklist.*;
import com.relodoc.common.exception.*;
import com.relodoc.notification.NotificationService;
import com.relodoc.storage.*;
import com.relodoc.user.*;

import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class DocumentServiceTest {
    @Test
    void draftCannotSkipSubmission() {
        var d = mock(Document.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(d, "status", DocumentStatus.DRAFT);
        assertThatThrownBy(() -> d.review(ReviewDecision.APPROVED))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectionRequiresCommentAndPersistsNoDecision() {
        var repo = mock(DocumentRepository.class);
        var reviews = mock(DocumentReviewRepository.class);
        var item = mock(ChecklistItem.class);
        var c = mock(RelocationCase.class);
        var owner = mock(User.class);
        var d = mock(Document.class);
        UUID id = UUID.randomUUID(), expert = UUID.randomUUID();
        when(repo.findLiveForUpdate(id)).thenReturn(Optional.of(d));
        when(d.getChecklistItem()).thenReturn(item);
        when(item.getRelocationCase()).thenReturn(c);
        when(c.getStatus()).thenReturn(CaseStatus.ACTIVE);
        when(d.getUploadedBy()).thenReturn(owner);
        when(owner.getId()).thenReturn(UUID.randomUUID());
        when(d.getStatus()).thenReturn(DocumentStatus.UNDER_REVIEW);
        when(d.getVersion()).thenReturn(1L);
        var s =
                new DocumentService(
                        repo,
                        mock(ChecklistItemRepository.class),
                        mock(UserRepository.class),
                        reviews,
                        mock(DocumentMapper.class),
                        mock(StorageService.class),
                        mock(StorageDeletionService.class),
                        mock(NotificationService.class),
                        Clock.systemUTC(),
                        mock(PlatformTransactionManager.class));
        assertThatThrownBy(
                        () ->
                                s.review(
                                        expert,
                                        id,
                                        new DocumentDtos.Review(ReviewDecision.REJECTED, " ", 1L)))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(reviews);
        verify(d, never()).review(any());
    }

    @Test
    void expiredApprovalDoesNotCountAsReady() {
        var d = mock(Document.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(d, "status", DocumentStatus.APPROVED);
        ReflectionTestUtils.setField(d, "expiresOn", LocalDate.of(2026, 1, 1));
        assertThat(d.isValidOn(LocalDate.of(2026, 1, 1))).isTrue();
        assertThat(d.isValidOn(LocalDate.of(2026, 1, 2))).isFalse();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(ReviewDecision.class)
    void submittedDocumentAcceptsBothExpertDecisions(ReviewDecision decision) {
        var d = mock(Document.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(d, "status", DocumentStatus.UNDER_REVIEW);
        d.review(decision);
        assertThat(d.getStatus()).isEqualTo(DocumentStatus.valueOf(decision.name()));
        assertThatThrownBy(() -> d.review(decision)).isInstanceOf(IllegalStateException.class);
    }
}
