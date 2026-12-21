package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.*;

class RelocationCaseControllerIT extends IntegrationTestSupport {
    @Test
    void manualStepRequiresOwnerAndCurrentVersion() throws Exception {
        var u = register();
        var c = createCase(u);
        var item = c.get("items").get(2);
        String path = "/api/v1/checklist-items/" + item.get("id").asText();
        String data =
                json.writeValueAsString(
                        Map.of("completed", true, "version", item.get("version").asLong()));
        mvc.perform(
                        patch(path)
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(data))
                .andExpect(status().isOk());
        mvc.perform(
                        patch(path)
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(data))
                .andExpect(status().isConflict());
        mvc.perform(
                        get("/api/v1/cases/" + c.get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(jsonPath("$.readiness").value(33));
    }

    @Test
    void invalidPaginationAndMissingTemplateHaveExplicitErrors() throws Exception {
        var u = register();
        mvc.perform(
                        get("/api/v1/cases")
                                .param("size", "101")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(
                        post("/api/v1/cases")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "title",
                                                        "Move",
                                                        "templateId",
                                                        UUID.randomUUID()))))
                .andExpect(status().isNotFound());
    }
}
