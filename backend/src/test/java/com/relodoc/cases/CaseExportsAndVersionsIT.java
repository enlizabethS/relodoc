package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.io.*;
import java.util.*;
import java.util.zip.*;

class CaseExportsAndVersionsIT extends IntegrationTestSupport {
    private JsonNode approve(Session user, Session admin, JsonNode uploaded) throws Exception {
        var submitted =
                body(
                        mvc.perform(
                                        post("/api/v1/documents/"
                                                        + uploaded.get("id").asText()
                                                        + "/submit")
                                                .header("Authorization", "Bearer " + user.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        return body(
                mvc.perform(
                                post("/api/v1/admin/documents/"
                                                + uploaded.get("id").asText()
                                                + "/review")
                                        .header("Authorization", "Bearer " + admin.access())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "decision",
                                                                "APPROVED",
                                                                "comment",
                                                                "Verified",
                                                                "version",
                                                                submitted
                                                                        .get("version")
                                                                        .asLong()))))
                        .andExpect(status().isOk())
                        .andReturn());
    }

    @Test
    void exportIsOwnerScopedAndZipContainsOnlyTheLatestApprovedValidCopy() throws Exception {
        var u = register();
        var a = admin();
        var stranger = register();
        var c = createCase(u);
        String caseId = c.get("id").asText(), item = c.get("items").get(0).get("id").asText();
        var v1 = body(upload(u, item, PDF, "application/pdf"));
        approve(u, a, v1);
        var v2 = body(upload(u, item, PDF, "application/pdf"));
        assertThat(v2.get("uploadRevision").asInt()).isEqualTo(2);
        mvc.perform(
                        get("/api/v1/cases/" + caseId + "/export/documents.zip")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isConflict());
        approve(u, a, v2);
        var bytes =
                mvc.perform(
                                get("/api/v1/cases/" + caseId + "/export/documents.zip")
                                        .header("Authorization", "Bearer " + u.access()))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("application/zip"))
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            var entry = zip.getNextEntry();
            assertThat(entry.getName()).startsWith("01_v2_").doesNotContain("/");
            assertThat(zip.readAllBytes()).isEqualTo(PDF);
            assertThat(zip.getNextEntry()).isNull();
        }
        mvc.perform(
                        get("/api/v1/cases/" + caseId + "/export/documents.zip")
                                .header("Authorization", "Bearer " + stranger.access()))
                .andExpect(status().isNotFound());
        mvc.perform(
                        get("/api/v1/cases/" + caseId + "/export/inventory.pdf")
                                .header("Authorization", "Bearer " + stranger.access()))
                .andExpect(status().isNotFound());
    }

    @Test
    void pdfSupportsBothLanguagesAndTargetDateKeepsLegacyAlias() throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        var changed =
                body(
                        mvc.perform(
                                        patch("/api/v1/cases/" + id)
                                                .header("Authorization", "Bearer " + u.access())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        json.writeValueAsBytes(
                                                                Map.of(
                                                                        "title",
                                                                        "Опись · Линц",
                                                                        "status",
                                                                        "ACTIVE",
                                                                        "version",
                                                                        c.get("version").asLong(),
                                                                        "targetSubmissionDate",
                                                                        "2027-04-01"))))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(changed.get("targetSubmissionDate").asText()).isEqualTo("2027-04-01");
        assertThat(changed.get("plannedSubmissionOn").asText()).isEqualTo("2027-04-01");
        for (String language : List.of("ru", "en")) {
            byte[] bytes =
                    mvc.perform(
                                    get("/api/v1/cases/" + id + "/export/inventory.pdf")
                                            .param("lang", language)
                                            .header("Authorization", "Bearer " + u.access()))
                            .andExpect(status().isOk())
                            .andExpect(content().contentType("application/pdf"))
                            .andReturn()
                            .getResponse()
                            .getContentAsByteArray();
            try (var pdf = org.apache.pdfbox.Loader.loadPDF(bytes)) {
                String text = new org.apache.pdfbox.text.PDFTextStripper().getText(pdf);
                assertThat(text)
                        .contains("Опись · Линц")
                        .contains(language.equals("ru") ? "Опись документов" : "Document inventory")
                        .contains("PENDING");
            }
        }
    }

    @Test
    void revisionsRemainMonotonicAfterDeletionAndHistoricalCommentsStayAccessible()
            throws Exception {
        var u = register();
        var a = admin();
        var c = createCase(u);
        String item = c.get("items").get(0).get("id").asText();
        var v1 = body(upload(u, item, PDF, "application/pdf"));
        approve(u, a, v1);
        var v2 = body(upload(u, item, PDF, "application/pdf"));
        mvc.perform(
                        delete("/api/v1/documents/" + v2.get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isNoContent());
        var v3 = body(upload(u, item, PDF, "application/pdf"));
        assertThat(v3.get("uploadRevision").asInt()).isEqualTo(3);
        var h =
                body(
                        mvc.perform(
                                        get("/api/v1/checklist-items/" + item + "/documents")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(h.get("content").get(0).get("uploadRevision").asInt()).isEqualTo(3);
        assertThat(h.get("content").get(1).get("reviews").get(0).get("comment").asText())
                .isEqualTo("Verified");
    }

    @Test
    void simultaneousUploadsReceiveDistinctMonotonicRevisions() throws Exception {
        var u = register();
        var c = createCase(u);
        String item = c.get("items").get(0).get("id").asText();
        var start = new java.util.concurrent.CountDownLatch(1);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Integer> task =
                    () -> {
                        start.await();
                        var response = upload(u, item, PDF, "application/pdf");
                        assertThat(response.getResponse().getStatus()).isEqualTo(201);
                        return body(response).get("uploadRevision").asInt();
                    };
            var first = pool.submit(task);
            var second = pool.submit(task);
            start.countDown();
            assertThat(
                            List.of(
                                    first.get(15, java.util.concurrent.TimeUnit.SECONDS),
                                    second.get(15, java.util.concurrent.TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(1, 2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void serverCapsCertificateExpiryAtItsIssueDateRuleAndRejectsFutureIssueDates()
            throws Exception {
        var u = register();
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
                                                                        "Freshness",
                                                                        "templateId",
                                                                        "80000000-0000-4000-8000-000000000001"))))
                                .andExpect(status().isCreated())
                                .andReturn());
        JsonNode passport = null, police = null;
        for (var item : c.get("items")) {
            if ("ELIGIBILITY".equals(item.path("stepKey").asText())) passport = item;
            if ("POLICE".equals(item.path("stepKey").asText())) police = item;
        }
        mvc.perform(
                        patch("/api/v1/checklist-items/" + passport.get("id").asText())
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "completed",
                                                        true,
                                                        "version",
                                                        passport.get("version").asLong()))))
                .andExpect(status().isOk());
        var issued = java.time.LocalDate.now(java.time.Clock.systemUTC()).minusMonths(2);
        String path = "/api/v1/checklist-items/" + police.get("id").asText() + "/documents";
        var result =
                body(
                        mvc.perform(
                                        multipart(path)
                                                .file(
                                                        new org.springframework.mock.web
                                                                .MockMultipartFile(
                                                                "file",
                                                                "scan.pdf",
                                                                "application/pdf",
                                                                PDF))
                                                .param("issuedOn", issued.toString())
                                                .param("expiresOn", issued.plusYears(1).toString())
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isCreated())
                                .andReturn());
        assertThat(result.get("expiresOn").asText()).isEqualTo(issued.plusMonths(3).toString());
        mvc.perform(
                        multipart(path)
                                .file(
                                        new org.springframework.mock.web.MockMultipartFile(
                                                "file", "future.pdf", "application/pdf", PDF))
                                .param(
                                        "issuedOn",
                                        java.time.LocalDate.now(java.time.Clock.systemUTC())
                                                .plusDays(1)
                                                .toString())
                                .param("expiresOn", issued.plusYears(1).toString())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isBadRequest());
    }
}
