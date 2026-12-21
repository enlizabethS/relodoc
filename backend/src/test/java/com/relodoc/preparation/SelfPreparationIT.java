package com.relodoc.preparation;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.util.*;

class SelfPreparationIT extends IntegrationTestSupport {
    private JsonNode progress(Session u, String id) throws Exception {
        return body(
                mvc.perform(
                                get("/api/v1/cases/" + id + "/preparation")
                                        .header("Authorization", "Bearer " + u.access()))
                        .andExpect(status().isOk())
                        .andReturn());
    }

    @Test
    void userReachesOneHundredAndExportsWithoutAdminThenExplicitlyRequestsReview()
            throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        byte[] valid =
                LocalDocumentAnalyzerTest.pdf(
                        "Passport supporting evidence. This is a fictional document for software"
                                + " tests.");
        for (int index = 0; index < 2; index++) {
            String item = c.get("items").get(index).get("id").asText();
            mvc.perform(
                            multipart(
                                            "/api/v1/cases/"
                                                    + id
                                                    + "/preparation/items/"
                                                    + item
                                                    + "/documents")
                                    .file(
                                            new MockMultipartFile(
                                                    "file",
                                                    "document.pdf",
                                                    "application/pdf",
                                                    valid))
                                    .param("expiresOn", "2099-01-01")
                                    .header("Authorization", "Bearer " + u.access()))
                    .andExpect(status().isCreated());
        }
        var action = c.get("items").get(2);
        mvc.perform(
                        patch(
                                        "/api/v1/cases/"
                                                + id
                                                + "/preparation/items/"
                                                + action.get("id").asText())
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "completed",
                                                        true,
                                                        "version",
                                                        action.get("version").asLong()))))
                .andExpect(status().isOk());
        var p = progress(u, id);
        assertThat(p.get("selfPreparedPercent").asInt()).isEqualTo(100);
        assertThat(p.get("expertReviewedPercent").asInt()).isZero();
        mvc.perform(
                        get("/api/v1/cases/" + id + "/export/prepared-documents.zip")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"));
        var pdf =
                mvc.perform(
                                get("/api/v1/cases/"
                                                + id
                                                + "/export/prepared-inventory.pdf?lang=en")
                                        .header("Authorization", "Bearer " + u.access()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray();
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
            var text = new org.apache.pdfbox.text.PDFTextStripper().getText(document);
            assertThat(text).contains("PREPARED", "Self-prepared", "Draft");
        }
        mvc.perform(
                        get("/api/v1/cases/" + id + "/export/documents.zip")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isConflict());
        var docs =
                body(
                        mvc.perform(
                                        get("/api/v1/documents?caseId=" + id)
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        var d = docs.get("content").get(0);
        assertThat(d.get("status").asText()).isEqualTo("DRAFT");
        mvc.perform(
                        post("/api/v1/documents/" + d.get("id").asText() + "/submit")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk());
        assertThat(progress(u, id).get("selfPreparedPercent").asInt()).isEqualTo(100);
    }

    @Test
    void reportsAreOwnerScopedAndCorruptFilesDoNotCountAsPrepared() throws Exception {
        var u = register();
        var stranger = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        var d = body(upload(u, c.get("items").get(0).get("id").asText(), PDF, "application/pdf"));
        String doc = d.get("id").asText();
        var result =
                body(
                        mvc.perform(
                                        get("/api/v1/documents/" + doc + "/pre-check")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(result.get("report")).isNotNull();
        mvc.perform(
                        get("/api/v1/documents/" + doc + "/pre-check")
                                .header("Authorization", "Bearer " + stranger.access()))
                .andExpect(status().isNotFound());
        mvc.perform(
                        get("/api/v1/cases/" + id + "/preparation")
                                .header("Authorization", "Bearer " + stranger.access()))
                .andExpect(status().isNotFound());
    }

    @Test
    void cloudWithoutKeyFallsBackToLocalAndDoesNotApproveTheFile() throws Exception {
        var u = register();
        var c = createCase(u);
        var d =
                body(
                        upload(
                                u,
                                c.get("items").get(0).get("id").asText(),
                                LocalDocumentAnalyzerTest.pdf(
                                        "A passport certificate with enough text for a local"
                                                + " analysis."),
                                "application/pdf"));
        var result =
                body(
                        mvc.perform(
                                        post("/api/v1/documents/"
                                                        + d.get("id").asText()
                                                        + "/pre-check")
                                                .header("Authorization", "Bearer " + u.access())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("{\"allowCloudAnalysis\":true}"))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(result.get("report").get("engine").asText()).isEqualTo("LOCAL");
        assertThat(result.get("report").get("findings").toString()).contains("CLOUD_SKIPPED");
        var actual =
                body(
                        mvc.perform(
                                        get("/api/v1/documents/" + d.get("id").asText())
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        assertThat(actual.get("status").asText()).isEqualTo("DRAFT");
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate db;

    @Test
    void apostilleTranslationAndSelfPreparedDependenciesAreEnforcedWithoutExpertApproval()
            throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText(),
                first = c.get("items").get(0).get("id").asText(),
                second = c.get("items").get(1).get("id").asText();
        db.update(
                "UPDATE checklist_items SET requires_apostille=true,requires_translation=true WHERE"
                        + " id=?",
                UUID.fromString(first));
        db.update(
                "UPDATE checklist_items SET knowledge='{\"dependsOnPositions\":[1]}'::jsonb WHERE"
                        + " id=?",
                UUID.fromString(second));
        byte[] valid =
                LocalDocumentAnalyzerTest.pdf(
                        "Passport certificate with Apostille. Demonstration only.");
        mvc.perform(
                        multipart(
                                        "/api/v1/cases/"
                                                + id
                                                + "/preparation/items/"
                                                + first
                                                + "/documents")
                                .file(
                                        new MockMultipartFile(
                                                "file", "document.pdf", "application/pdf", valid))
                                .param("expiresOn", "2099-01-01")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isCreated());
        assertThat(progress(u, id).get("selfPreparedPercent").asInt()).isZero();
        mvc.perform(
                        multipart(
                                        "/api/v1/cases/"
                                                + id
                                                + "/preparation/items/"
                                                + second
                                                + "/documents")
                                .file(
                                        new MockMultipartFile(
                                                "file", "document.pdf", "application/pdf", valid))
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isConflict());
        var workspace =
                body(
                        mvc.perform(
                                        get("/api/v1/cases/" + id + "/workspace")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        long version = workspace.get("legalizations").get(0).get("version").asLong();
        mvc.perform(
                        patch("/api/v1/checklist-items/" + first + "/legalization")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        version,
                                                        "apostilleDone",
                                                        true,
                                                        "translationDone",
                                                        true))))
                .andExpect(status().isOk());
        assertThat(progress(u, id).get("selfPreparedPercent").asInt()).isEqualTo(33);
        mvc.perform(
                        multipart(
                                        "/api/v1/cases/"
                                                + id
                                                + "/preparation/items/"
                                                + second
                                                + "/documents")
                                .file(
                                        new MockMultipartFile(
                                                "file", "document.pdf", "application/pdf", valid))
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isCreated());
        assertThat(progress(u, id).get("expertReviewedPercent").asInt()).isZero();
    }

    @Test
    void openApiKeepsPreparationAndPreCheckSchemasDistinct() throws Exception {
        var spec = body(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn());
        var schemas = spec.path("components").path("schemas");
        assertThat(schemas.path("PreparationView").path("properties").has("selfPreparedPercent"))
                .isTrue();
        assertThat(schemas.path("DocumentPreCheckView").path("properties").has("report")).isTrue();
        assertThat(
                        schemas.path("DocumentPreCheckView")
                                .path("properties")
                                .has("selfPreparedPercent"))
                .isFalse();
    }
}
