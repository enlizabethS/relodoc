package com.relodoc.document;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.*;

class DocumentControllerIT extends IntegrationTestSupport {
    @Test
    void uploadDownloadReviewAndNotificationCycle() throws Exception {
        var u = register();
        var a = admin();
        var c = createCase(u);
        var uploaded = upload(u, c.get("items").get(0).get("id").asText(), PDF, "application/pdf");
        assertThat(uploaded.getResponse().getStatus()).isEqualTo(201);
        String id = body(uploaded).get("id").asText();
        String path = "/api/v1/documents/" + id;
        mvc.perform(get(path + "/content").header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PDF))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(
                        get("/api/v1/admin/documents/" + id + "/content")
                                .header("Authorization", "Bearer " + a.access()))
                .andExpect(status().isNotFound());
        var submitted =
                body(
                        mvc.perform(
                                        post(path + "/submit")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        mvc.perform(
                        post("/api/v1/admin/documents/" + id + "/review")
                                .header("Authorization", "Bearer " + a.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "decision",
                                                        "REJECTED",
                                                        "version",
                                                        submitted.get("version").asLong()))))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        post("/api/v1/admin/documents/" + id + "/review")
                                .header("Authorization", "Bearer " + a.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "decision",
                                                        "APPROVED",
                                                        "version",
                                                        submitted.get("version").asLong()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviews.length()").value(1));
        mvc.perform(
                        get("/api/v1/cases/" + c.get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(jsonPath("$.readiness").value(33));
        mvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(delete(path).header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isNoContent());
        mvc.perform(get(path + "/content").header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongOwnerAndMimeCannotUpload() throws Exception {
        var u = register();
        var other = register();
        String item = createCase(u).get("items").get(0).get("id").asText();
        assertThat(upload(other, item, PDF, "application/pdf").getResponse().getStatus())
                .isEqualTo(404);
        assertThat(
                        upload(u, item, "not pdf".getBytes(), "application/pdf")
                                .getResponse()
                                .getStatus())
                .isEqualTo(415);
        var d = body(upload(u, item, PDF, "application/pdf"));
        mvc.perform(
                        get("/api/v1/documents/" + d.get("id").asText() + "/content")
                                .header("Authorization", "Bearer " + other.access()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectedRevisionKeepsCommentAndReplacementGetsANewIdentity() throws Exception {
        var owner = register();
        var expert = admin();
        var c = createCase(owner);
        String item = c.get("items").get(0).get("id").asText();
        String id = body(upload(owner, item, PDF, "application/pdf")).get("id").asText();
        var submitted =
                body(
                        mvc.perform(
                                        post("/api/v1/documents/" + id + "/submit")
                                                .header(
                                                        "Authorization",
                                                        "Bearer " + owner.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        mvc.perform(
                        post("/api/v1/admin/documents/" + id + "/review")
                                .header("Authorization", "Bearer " + expert.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "decision",
                                                        "REJECTED",
                                                        "comment",
                                                        "The scan is unreadable",
                                                        "version",
                                                        submitted.get("version").asLong()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviews[0].comment").value("The scan is unreadable"));
        var replacement = body(upload(owner, item, PDF, "application/pdf"));
        assertThat(replacement.get("id").asText()).isNotEqualTo(id);
        mvc.perform(
                        get("/api/v1/documents/" + id)
                                .header("Authorization", "Bearer " + owner.access()))
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(
                        get("/api/v1/notifications")
                                .header("Authorization", "Bearer " + owner.access()))
                .andExpect(jsonPath("$.content[?(@.kind == 'DOCUMENT_REJECTED')]").isNotEmpty());
    }
}
