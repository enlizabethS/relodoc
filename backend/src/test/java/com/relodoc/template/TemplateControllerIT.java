package com.relodoc.template;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.*;

class TemplateControllerIT extends IntegrationTestSupport {
    @Test
    void templateChangesDoNotRewriteExistingCase() throws Exception {
        var a = admin();
        var u = register();
        Map<String, Object> data =
                new HashMap<>(
                        Map.of(
                                "countryCode",
                                "AT",
                                "title",
                                "Original",
                                "description",
                                "",
                                "published",
                                true,
                                "archived",
                                false,
                                "items",
                                List.of(
                                        Map.of(
                                                "title",
                                                "Original step",
                                                "instructions",
                                                "",
                                                "required",
                                                true,
                                                "documentRequired",
                                                false,
                                                "expiryRequired",
                                                false))));
        var made =
                body(
                        mvc.perform(
                                        post("/api/v1/admin/templates")
                                                .header("Authorization", "Bearer " + a.access())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(json.writeValueAsBytes(data)))
                                .andExpect(status().isCreated())
                                .andReturn());
        String tid = made.get("id").asText();
        var c =
                body(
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
                                                                        tid))))
                                .andExpect(status().isCreated())
                                .andReturn());
        data.put("version", made.get("version").asLong());
        data.put(
                "items",
                List.of(
                        Map.of(
                                "title",
                                "Updated step",
                                "instructions",
                                "",
                                "required",
                                true,
                                "documentRequired",
                                false,
                                "expiryRequired",
                                false)));
        mvc.perform(
                        put("/api/v1/admin/templates/" + tid)
                                .header("Authorization", "Bearer " + a.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsBytes(data)))
                .andExpect(status().isOk());
        mvc.perform(
                        get("/api/v1/cases/" + c.get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(jsonPath("$.items[0].title").value("Original step"));
    }
}
