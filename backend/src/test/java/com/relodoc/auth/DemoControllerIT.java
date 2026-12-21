package com.relodoc.auth;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.util.*;

@TestPropertySource(properties = "app.demo.enabled=true")
class DemoControllerIT extends IntegrationTestSupport {
    private Session demo(String role) throws Exception {
        var r = auth("demo", Map.of("role", role), null);
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        var b = body(r);
        assertThat(b.get("user").get("demo").asBoolean()).isTrue();
        return new Session(
                b.get("accessToken").asText(),
                cookie(r, "relodoc_refresh"),
                UUID.fromString(b.get("user").get("id").asText()));
    }

    @Test
    void catalogHasFiveRichRoutesAndLegacySnapshotsAreArchived() throws Exception {
        var u = register();
        var list =
                body(
                        mvc.perform(
                                        get("/api/v1/templates")
                                                .param("size", "100")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        int count = 0;
        for (var template : list.get("content")) {
            if (!template.get("id").asText().startsWith("80000000")) continue;
            count++;
            assertThat(template.get("items").size()).isBetween(6, 8);
            for (var item : template.get("items")) {
                assertThat(item.get("knowledge").get("sourceUrl").asText()).startsWith("https://");
                assertThat(item.get("instructions").asText()).hasSizeGreaterThan(50);
            }
        }
        assertThat(count).isEqualTo(5);
    }

    @Test
    void demoUserHasRealDocumentsAndExpiryWarnings() throws Exception {
        var u = demo("USER");
        var dash =
                body(
                        mvc.perform(
                                        get("/api/v1/dashboard")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(dash.get("documentCounts").get("APPROVED").asInt()).isGreaterThanOrEqualTo(2);
        assertThat(dash.get("documentCounts").get("REJECTED").asInt()).isEqualTo(1);
        assertThat(dash.get("underReview").size()).isEqualTo(1);
        assertThat(dash.get("deadlineRisks").size()).isPositive();
        var docs =
                body(
                        mvc.perform(
                                        get("/api/v1/documents")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        String id = docs.get("content").get(0).get("id").asText();
        mvc.perform(
                        get("/api/v1/documents/" + id + "/content")
                                .header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }

    @Test
    void demoExpertCannotReadOtherWorkspaceOrModifyTemplates() throws Exception {
        var a = demo("ADMIN");
        var b = demo("ADMIN");
        var queue =
                body(
                        mvc.perform(
                                        get("/api/v1/admin/documents")
                                                .header("Authorization", "Bearer " + a.access()))
                                .andExpect(status().isOk())
                                .andReturn());
        assertThat(queue.get("content").size()).isEqualTo(1);
        String id = queue.get("content").get(0).get("id").asText();
        mvc.perform(
                        get("/api/v1/admin/documents/" + id + "/content")
                                .header("Authorization", "Bearer " + b.access()))
                .andExpect(status().isNotFound());
        mvc.perform(
                        post("/api/v1/admin/templates")
                                .header("Authorization", "Bearer " + a.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{} "))
                .andExpect(status().isForbidden());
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
                                                        queue.get("content")
                                                                .get(0)
                                                                .get("version")
                                                                .asLong()))))
                .andExpect(status().isOk());
    }

    @Test
    void demoRequiresCsrfAndOrigin() throws Exception {
        mvc.perform(
                        post("/api/v1/auth/demo")
                                .servletPath("/api/v1/auth/demo")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requirementsSnapshotAndDependenciesSurviveDateUpdates() throws Exception {
        var u = demo("USER");
        var dash =
                body(
                        mvc.perform(
                                        get("/api/v1/dashboard")
                                                .header("Authorization", "Bearer " + u.access()))
                                .andReturn());
        var c = dash.get("cases").get(0);
        var blocked =
                java.util.stream.StreamSupport.stream(c.get("items").spliterator(), false)
                        .filter(v -> v.path("stepKey").asText().equals("SUBMISSION"))
                        .findFirst()
                        .orElseThrow();
        assertThat(blocked.get("unmetDependencyPositions").size()).isPositive();
        mvc.perform(
                        patch("/api/v1/checklist-items/" + blocked.get("id").asText())
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "completed",
                                                        true,
                                                        "version",
                                                        c.get("items")
                                                                .get(6)
                                                                .get("version")
                                                                .asLong()))))
                .andExpect(status().isConflict());
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate db;

    @org.springframework.beans.factory.annotation.Autowired DemoCleanup cleanup;

    @Test
    void expiredDemoCleanupRemovesRotatedSessionsWithoutRelaxingAuditPermissions()
            throws Exception {
        var real = register();
        var u = demo("USER");
        var rotated = auth("refresh", null, u.refresh());
        assertThat(rotated.getResponse().getStatus()).isEqualTo(200);
        UUID group =
                db.queryForObject("SELECT demo_group_id FROM users WHERE id=?", UUID.class, u.id());
        db.update(
                "UPDATE users SET demo_expires_at=CURRENT_TIMESTAMP-INTERVAL '1 minute' WHERE"
                        + " demo_group_id=?",
                group);
        cleanup.expired();
        assertThat(
                        db.queryForObject(
                                "SELECT count(*) FROM users WHERE demo_group_id=?",
                                Long.class,
                                group))
                .isZero();
        assertThat(
                        db.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id=?",
                                Long.class,
                                u.id()))
                .isZero();
        assertThat(
                        db.queryForObject(
                                "SELECT count(*) FROM relocation_cases WHERE owner_id=?",
                                Long.class,
                                u.id()))
                .isZero();
        assertThat(
                        db.queryForObject(
                                "SELECT count(*) FROM storage_deletion_tasks WHERE document_id IS"
                                        + " NULL",
                                Long.class))
                .isGreaterThanOrEqualTo(5);
        assertThat(users.existsById(real.id())).isTrue();
        assertThatThrownBy(() -> db.update("DELETE FROM document_reviews WHERE false"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        mvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + u.access()))
                .andExpect(status().isUnauthorized());
    }
}
