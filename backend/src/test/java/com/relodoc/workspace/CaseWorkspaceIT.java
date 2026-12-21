package com.relodoc.workspace;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

class CaseWorkspaceIT extends IntegrationTestSupport {
    @Autowired JdbcTemplate db;

    private JsonNode getWorkspace(Session u, String id) throws Exception {
        return body(
                mvc.perform(
                                get("/api/v1/cases/" + id + "/workspace")
                                        .header("Authorization", "Bearer " + u.access()))
                        .andExpect(status().isOk())
                        .andReturn());
    }

    private JsonNode addMember(Session u, String id, String role) throws Exception {
        return body(
                mvc.perform(
                                post("/api/v1/cases/" + id + "/members")
                                        .header("Authorization", "Bearer " + u.access())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "role",
                                                                role,
                                                                "displayName",
                                                                "Alex"))))
                        .andExpect(status().isOk())
                        .andReturn());
    }

    private JsonNode share(Session u, String id) throws Exception {
        return body(
                mvc.perform(
                                post("/api/v1/cases/" + id + "/shares")
                                        .header("Authorization", "Bearer " + u.access())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"hours\":24}"))
                        .andExpect(status().isCreated())
                        .andReturn());
    }

    @Test
    void familyGenerationLegalizationAndOwnerProtectionRemainIndependentFromDocumentApproval()
            throws Exception {
        var u = register();
        var other = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        assertThat(getWorkspace(u, id).get("members").size()).isEqualTo(1);
        var w = addMember(u, id, "CHILD");
        assertThat(w.get("members").size()).isEqualTo(2);
        var updated =
                body(
                        mvc.perform(
                                        get("/api/v1/cases/" + id)
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        assertThat(updated.get("items").size()).isEqualTo(6);
        JsonNode legal = null;
        for (var item : w.get("legalizations"))
            if (item.get("requiresApostille").asBoolean()) legal = item;
        assertThat(legal).isNotNull();
        String itemId = legal.get("itemId").asText();
        long version = legal.get("version").asLong();
        var marked =
                body(
                        mvc.perform(
                                        patch("/api/v1/checklist-items/" + itemId + "/legalization")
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
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(marked.get("apostilleDone").asBoolean()).isTrue();
        assertThat(marked.get("version").asLong()).isGreaterThan(version);
        mvc.perform(
                        patch("/api/v1/checklist-items/" + itemId + "/legalization")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        version,
                                                        "apostilleDone",
                                                        false,
                                                        "translationDone",
                                                        false))))
                .andExpect(status().isConflict());
        mvc.perform(
                        get("/api/v1/cases/" + id + "/workspace")
                                .header("Authorization", "Bearer " + other.access()))
                .andExpect(status().isNotFound());
        mvc.perform(
                        post("/api/v1/cases/" + id + "/members")
                                .header("Authorization", "Bearer " + other.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"CHILD\",\"displayName\":\"X\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(
                        patch("/api/v1/checklist-items/" + itemId + "/legalization")
                                .header("Authorization", "Bearer " + other.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        marked.get("version").asLong(),
                                                        "apostilleDone",
                                                        false,
                                                        "translationDone",
                                                        false))))
                .andExpect(status().isNotFound());
    }

    @Test
    void removalRetainsUploadedBytesAndReviewHistoryAsOptionalStepsAndPrimaryCannotBeRemoved()
            throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        var w = addMember(u, id, "SPOUSE");
        var member = w.get("members").get(1);
        String itemId = w.get("legalizations").get(3).get("itemId").asText();
        var doc = body(upload(u, itemId, PDF, "application/pdf"));
        mvc.perform(
                        delete("/api/v1/cases/" + id + "/members/" + member.get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk());
        var current =
                body(
                        mvc.perform(
                                        get("/api/v1/cases/" + id)
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        for (var item : current.get("items"))
            if (item.get("position").asInt() > 3)
                assertThat(item.get("required").asBoolean()).isFalse();
        mvc.perform(
                        get("/api/v1/documents/" + doc.get("id").asText() + "/content")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PDF));
        mvc.perform(
                        delete(
                                        "/api/v1/cases/"
                                                + id
                                                + "/members/"
                                                + w.get("members").get(0).get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isConflict());
    }

    @Test
    void travelDatesUseOptimisticLockAndNeverOverwriteSubmissionDate() throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        var w = getWorkspace(u, id);
        var result =
                body(
                        mvc.perform(
                                        patch("/api/v1/cases/" + id + "/travel-dates")
                                                .header("Authorization", "Bearer " + u.access())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        json.writeValueAsBytes(
                                                                Map.of(
                                                                        "version",
                                                                        w.get("version").asLong(),
                                                                        "plannedArrivalDate",
                                                                        "2027-01-01",
                                                                        "plannedMoveInDate",
                                                                        "2027-01-08"))))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(result.get("plannedArrivalDate").asText()).isEqualTo("2027-01-01");
        assertThat(result.get("timeline").get("events").toString()).contains("2027-01-11");
        mvc.perform(
                        patch("/api/v1/cases/" + id + "/travel-dates")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        w.get("version").asLong(),
                                                        "plannedArrivalDate",
                                                        "2027-01-02"))))
                .andExpect(status().isConflict());
        mvc.perform(
                        patch("/api/v1/cases/" + id + "/travel-dates")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        result.get("version").asLong(),
                                                        "plannedArrivalDate",
                                                        "2027-02-01",
                                                        "plannedMoveInDate",
                                                        "2027-01-01"))))
                .andExpect(status().isBadRequest());
        assertThat(
                        body(mvc.perform(
                                                get("/api/v1/cases/" + id)
                                                        .header(
                                                                "Authorization",
                                                                "Bearer " + u.access()))
                                        .andReturn())
                                .get("targetSubmissionDate")
                                .isNull())
                .isTrue();
    }

    @Test
    void guestCanReadAndDownloadButCannotMutateOrEscapeCaseAndRevocationIsImmediate()
            throws Exception {
        var u = register();
        var stranger = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        var doc = body(upload(u, c.get("items").get(0).get("id").asText(), PDF, "application/pdf"));
        var otherCase = createCase(stranger);
        var otherDoc =
                body(
                        upload(
                                stranger,
                                otherCase.get("items").get(0).get("id").asText(),
                                PDF,
                                "application/pdf"));
        var created = share(u, id);
        String token = created.get("token").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        var view =
                mvc.perform(get("/api/v1/shared/case").header("X-Share-Token", token))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Cache-Control", "no-store, private"))
                        .andReturn();
        assertThat(body(view).get("documents").size()).isEqualTo(1);
        assertThat(view.getResponse().getContentAsString())
                .doesNotContain("storageKey", "passwordHash", "tokenHash", "accessToken");
        mvc.perform(
                        get("/api/v1/shared/documents/" + doc.get("id").asText() + "/content")
                                .header("X-Share-Token", token))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PDF));
        mvc.perform(
                        get("/api/v1/shared/documents/" + otherDoc.get("id").asText() + "/content")
                                .header("X-Share-Token", token))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/shared/case").header("X-Share-Token", token))
                .andExpect(status().isForbidden());
        mvc.perform(
                        patch("/api/v1/cases/" + id)
                                .header("X-Share-Token", token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        delete(
                                        "/api/v1/cases/"
                                                + id
                                                + "/shares/"
                                                + created.get("link").get("id").asText())
                                .header("Authorization", "Bearer " + stranger.access()))
                .andExpect(status().isNotFound());
        mvc.perform(
                        delete(
                                        "/api/v1/cases/"
                                                + id
                                                + "/shares/"
                                                + created.get("link").get("id").asText())
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/shared/case").header("X-Share-Token", token))
                .andExpect(status().isNotFound());
        mvc.perform(
                        get("/api/v1/shared/documents/" + doc.get("id").asText() + "/content")
                                .header("X-Share-Token", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void expiredAndUnknownTokensAreIndistinguishableAndListNeverReturnsToken() throws Exception {
        var u = register();
        String id = createCase(u).get("id").asText();
        var s = share(u, id);
        String token = s.get("token").asText();
        db.update(
                "UPDATE case_shares SET expires_at=CURRENT_TIMESTAMP-interval '1 second' WHERE"
                    + " id=?",
                UUID.fromString(s.get("link").get("id").asText()));
        mvc.perform(get("/api/v1/shared/case").header("X-Share-Token", token))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/shared/case").header("X-Share-Token", "a".repeat(43)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/shared/case")).andExpect(status().isNotFound());
        var list =
                mvc.perform(
                                get("/api/v1/cases/" + id + "/shares")
                                        .header("Authorization", "Bearer " + u.access()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(list).doesNotContain(token, "tokenHash");
        mvc.perform(
                        post("/api/v1/cases/" + id + "/shares")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"hours\":721}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void archivePreventsNewMutationsAndFamilyLimitsAreEnforced() throws Exception {
        var u = register();
        var c = createCase(u);
        String id = c.get("id").asText();
        mvc.perform(
                        post("/api/v1/cases/" + id + "/members")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"PRIMARY\",\"displayName\":\"X\"}"))
                .andExpect(status().isConflict());
        mvc.perform(
                        patch("/api/v1/cases/" + id)
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "version",
                                                        c.get("version").asLong(),
                                                        "title",
                                                        "Archived",
                                                        "status",
                                                        "ARCHIVED"))))
                .andExpect(status().isOk());
        mvc.perform(
                        post("/api/v1/cases/" + id + "/shares")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"hours\":1}"))
                .andExpect(status().isConflict());
        mvc.perform(
                        post("/api/v1/cases/" + id + "/members")
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"CHILD\",\"displayName\":\"X\"}"))
                .andExpect(status().isConflict());
    }
}
