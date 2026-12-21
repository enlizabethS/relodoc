package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.common.exception.*;
import com.relodoc.template.*;
import com.relodoc.user.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

@ExtendWith(MockitoExtension.class)
class RelocationCaseServiceTest {
    @Test
    void caseCopiesRequirementsAndRemainsIndependent() {
        var repo = mock(RelocationCaseRepository.class);
        var templates = mock(RequirementTemplateRepository.class);
        var users = mock(UserRepository.class);
        var mapper = mock(CaseMapper.class);
        var owner = new User("a@b.test", "hash", "Owner", UserRole.USER);
        var t = new RequirementTemplate("ES", "Source", "Details", null);
        ReflectionTestUtils.setField(t, "version", 3L);
        t.replaceItems(List.of(new TemplateItem("Passport", "Scan", 1, true, true, true)));
        t.publish();
        UUID tid = UUID.randomUUID(), uid = UUID.randomUUID();
        when(templates.findByIdForUpdate(tid)).thenReturn(Optional.of(t));
        when(users.getReferenceById(uid)).thenReturn(owner);
        when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        new RelocationCaseService(repo, templates, users, mapper)
                .create(uid, new CaseDtos.Create(tid, "Move"));
        var cap = org.mockito.ArgumentCaptor.forClass(RelocationCase.class);
        verify(repo).saveAndFlush(cap.capture());
        var c = cap.getValue();
        t.replaceItems(List.of(new TemplateItem("Other", "New", 1, true, false, false)));
        assertThat(c.getTemplateVersion()).isEqualTo(3);
        assertThat(c.getItems()).hasSize(1);
        assertThat(c.getItems().get(0).getTitle()).isEqualTo("Passport");
        assertThat(c.getItems().get(0).isExpiryRequired()).isTrue();
    }

    @Test
    void unpublishedTemplateCannotCreateCase() {
        var r = mock(RelocationCaseRepository.class);
        var t = mock(RequirementTemplateRepository.class);
        UUID id = UUID.randomUUID();
        when(t.findByIdForUpdate(id))
                .thenReturn(Optional.of(new RequirementTemplate("ES", "Draft", "", null)));
        var s = new RelocationCaseService(r, t, mock(UserRepository.class), mock(CaseMapper.class));
        assertThatThrownBy(() -> s.create(UUID.randomUUID(), new CaseDtos.Create(id, "Move")))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(r);
    }
}
