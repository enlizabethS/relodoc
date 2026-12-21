package com.relodoc.cases;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.*;

class SmartIntakeControllerIT extends IntegrationTestSupport {
    private JsonNode create(Session user, int route, boolean local, boolean ready)
            throws Exception {
        return body(
                mvc.perform(
                                post("/api/v1/cases")
                                        .header("Authorization", "Bearer " + user.access())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "title",
                                                                "Intake test",
                                                                "templateId",
                                                                "80000000-0000-4000-8000-00000000000"
                                                                        + route,
                                                                "intake",
                                                                Map.of(
                                                                        "location",
                                                                        local
                                                                                ? "DESTINATION"
                                                                                : "CONSULAR",
                                                                        "hasHousing",
                                                                        ready,
                                                                        "hasInsurance",
                                                                        ready,
                                                                        "hasFunding",
                                                                        ready)))))
                        .andExpect(status().isCreated())
                        .andReturn());
    }

    @Test
    void allFiveRoutesPersistAcyclicLocalizedPhasesAndRealIdDependencies() throws Exception {
        var u = register();
        for (int route = 1; route <= 5; route++)
            for (boolean local : List.of(false, true)) {
                var c = create(u, route, local, false);
                Set<String> seen = new HashSet<>();
                int phase = 1;
                for (var item : c.get("items")) {
                    assertThat(item.get("phase").asInt()).isGreaterThanOrEqualTo(phase);
                    phase = item.get("phase").asInt();
                    assertThat(item.get("localization").get("en").get("title").asText())
                            .isNotBlank()
                            .doesNotMatch(".*[А-Яа-я].*");
                    for (var id : item.get("dependsOnItemIds"))
                        assertThat(seen).contains(id.asText());
                    seen.add(item.get("id").asText());
                    assertThat(item.get("stepType").asText())
                            .isEqualTo(
                                    item.get("documentRequired").asBoolean()
                                            ? "DOCUMENT"
                                            : "ACTION");
                }
                var fetched =
                        body(
                                mvc.perform(
                                                get("/api/v1/cases/" + c.get("id").asText())
                                                        .header(
                                                                "Authorization",
                                                                "Bearer " + u.access()))
                                        .andExpect(status().isOk())
                                        .andReturn());
                assertThat(fetched.get("intake").get("location").asText())
                        .isEqualTo(local ? "DESTINATION" : "CONSULAR");
            }
    }

    @Test
    void uploadsAreRejectedUntilActionsCompleteAndClaimsDoNotApproveDocuments() throws Exception {
        var u = register();
        var c = create(u, 1, false, true);
        JsonNode admission = null, first = null;
        for (var item : c.get("items")) {
            if ("ADMISSION".equals(item.path("stepKey").asText())) admission = item;
            if ("ELIGIBILITY".equals(item.path("stepKey").asText())) first = item;
            if (item.path("stepKey").asText().startsWith("PREPARE_"))
                assertThat(item.get("completed").asBoolean()).isTrue();
            if (item.get("documentRequired").asBoolean())
                assertThat(item.get("completed").asBoolean()).isFalse();
        }
        assertThat(admission).isNotNull();
        assertThat(first).isNotNull();
        assertThat(
                        upload(u, admission.get("id").asText(), PDF, "application/pdf")
                                .getResponse()
                                .getStatus())
                .isEqualTo(409);
        mvc.perform(
                        patch("/api/v1/checklist-items/" + first.get("id").asText())
                                .header("Authorization", "Bearer " + u.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "completed",
                                                        true,
                                                        "version",
                                                        first.get("version").asLong()))))
                .andExpect(status().isOk());
        assertThat(
                        upload(u, admission.get("id").asText(), PDF, "application/pdf")
                                .getResponse()
                                .getStatus())
                .isEqualTo(201);
    }
}
