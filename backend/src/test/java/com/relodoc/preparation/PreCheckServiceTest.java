package com.relodoc.preparation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.cases.*;
import com.relodoc.checklist.*;
import com.relodoc.document.*;
import com.relodoc.storage.*;
import com.relodoc.template.*;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.*;
import java.time.*;
import java.util.*;

class PreCheckServiceTest {
    @Test
    void defaultNeverSendsDocumentsToCloud() throws Exception {
        var f = new Fixture();
        var report = f.service.local(f.doc);
        assertThat(report.usable()).isTrue();
        verifyNoInteractions(f.cloud);
    }

    @Test
    void providerFailureFallsBackWithoutApprovingAnything() throws Exception {
        var f = new Fixture();
        when(f.cloud.available()).thenReturn(true);
        when(f.cloud.analyze(anyString())).thenThrow(new IOException("Provider unavailable"));
        var result = f.service.run(f.owner, f.id, true);
        assertThat(result.report().engine()).isEqualTo("LOCAL");
        assertThat(result.report().findings()).anyMatch(x -> x.code().equals("CLOUD_FALLBACK"));
        verify(f.doc, never()).review(any());
    }

    @Test
    void explicitConsentCanAppendBilingualObservations() throws Exception {
        var f = new Fixture();
        when(f.cloud.available()).thenReturn(true);
        when(f.cloud.analyze(anyString()))
                .thenReturn(
                        List.of(
                                new PreCheckReport.Finding(
                                        "LLM_OBSERVATIONS",
                                        "WARN",
                                        "Проверьте реквизиты.",
                                        "Check the details.")));
        var result = f.service.run(f.owner, f.id, true);
        assertThat(result.report().engine()).isEqualTo("LOCAL_WITH_LLM");
        assertThat(result.report().usable()).isTrue();
        verify(f.doc).setPreCheck(any());
        verify(f.doc, never()).submit();
    }

    static class Fixture {
        UUID owner = UUID.randomUUID(), id = UUID.randomUUID();
        Document doc = mock(Document.class);
        CloudDocumentAnalyzer cloud = mock(CloudDocumentAnalyzer.class);
        DocumentPreCheckService service;

        Fixture() throws Exception {
            var repo = mock(DocumentRepository.class);
            var storage = mock(StorageService.class);
            var tm = mock(PlatformTransactionManager.class);
            when(tm.getTransaction(any())).thenAnswer(x -> new SimpleTransactionStatus());
            var item = mock(ChecklistItem.class);
            var c = mock(RelocationCase.class);
            when(item.getRelocationCase()).thenReturn(c);
            when(item.getKnowledge()).thenReturn(RequirementKnowledge.EMPTY);
            when(doc.getUploadedBy()).thenReturn(mock(com.relodoc.user.User.class));
            when(doc.getChecklistItem()).thenReturn(item);
            when(doc.getContentType()).thenReturn("application/pdf");
            when(doc.getStorageKey()).thenReturn("safe-key");
            when(doc.getVersion()).thenReturn(0L);
            when(repo.findOwned(id, owner)).thenReturn(Optional.of(doc));
            byte[] pdf =
                    LocalDocumentAnalyzerTest.pdf(
                            "Passport document with readable demonstration details only.");
            when(storage.open("safe-key")).thenAnswer(x -> new ByteArrayInputStream(pdf));
            service =
                    new DocumentPreCheckService(
                            repo,
                            storage,
                            new LocalDocumentAnalyzer(),
                            cloud,
                            Clock.systemUTC(),
                            tm);
        }
    }
}
