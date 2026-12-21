package com.relodoc.security;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;

import java.util.*;

class AccessControlIT extends IntegrationTestSupport {
    @Test
    void userCannotReadExpertQueueButAdminCan() throws Exception {
        var u = register();
        mvc.perform(get("/api/v1/admin/documents").header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isForbidden());
        var a = admin();
        mvc.perform(get("/api/v1/admin/documents").header("Authorization", "Bearer " + a.access()))
                .andExpect(status().isOk());
    }

    @Test
    void ownerCaseIsHiddenFromAnotherUser() throws Exception {
        var owner = register();
        var other = register();
        var c = createCase(owner);
        mvc.perform(
                        get("/api/v1/cases/" + c.get("id").asText())
                                .header("Authorization", "Bearer " + other.access()))
                .andExpect(status().isNotFound());
    }
}
