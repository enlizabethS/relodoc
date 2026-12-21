package com.relodoc.auth;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.*;

class AuthControllerIT extends IntegrationTestSupport {
    @Test
    void registrationSetsOnlyHttpOnlyRefreshAndMeIsProtected() throws Exception {
        var s = register();
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + s.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        assertThat(s.refresh().getValue()).isNotBlank();
    }

    @Test
    void badInputAndRoleInjectionAreRejected() throws Exception {
        var r =
                auth(
                        "register",
                        Map.of("email", "bad", "password", "short", "displayName", ""),
                        null);
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        r =
                auth(
                        "register",
                        Map.of(
                                "email",
                                UUID.randomUUID() + "@a.test",
                                "password",
                                PASSWORD,
                                "displayName",
                                "User",
                                "role",
                                "ADMIN"),
                        null);
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void csrfIsRequired() throws Exception {
        mvc.perform(
                        post("/api/v1/auth/login")
                                .servletPath("/api/v1/auth/login")
                                .header("Origin", ORIGIN)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }
}
