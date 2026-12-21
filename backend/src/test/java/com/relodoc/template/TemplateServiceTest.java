package com.relodoc.template;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.common.exception.*;

import org.junit.jupiter.api.*;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class TemplateServiceTest {
    @Test
    void publicationRequiresARequiredItem() {
        var t = new RequirementTemplate("AT", "Draft", "", null);
        t.replaceItems(List.of(new TemplateItem("Optional", "", 1, false, false, false)));
        assertThatThrownBy(t::publish).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void archivedTemplateCannotBeRepublished() {
        var t = new RequirementTemplate("AT", "Draft", "", null);
        t.replaceItems(List.of(new TemplateItem("Required", "", 1, true, false, false)));
        t.publish();
        t.archive(Instant.now());
        assertThat(t.isPublished()).isFalse();
        assertThatThrownBy(t::publish).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void invalidCountryRejectedByService() {
        var r = mock(RequirementTemplateRepository.class);
        var s =
                new TemplateService(
                        r,
                        mock(com.relodoc.user.UserRepository.class),
                        mock(TemplateMapper.class),
                        Clock.systemUTC(),
                        mock(jakarta.persistence.EntityManager.class));
        var w =
                new TemplateDtos.Write(
                        "ZZ",
                        "Title",
                        "",
                        false,
                        false,
                        List.of(new TemplateDtos.Item("Step", "", true, false, false)),
                        null);
        assertThatThrownBy(() -> s.save(UUID.randomUUID(), null, w))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(r);
    }
}
