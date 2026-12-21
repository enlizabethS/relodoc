package com.relodoc.telegram;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.*;

@TestPropertySource(
        properties = {
            "TELEGRAM_BOT_TOKEN=123456:ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_ab",
            "TELEGRAM_BOT_USERNAME=relodoc_test_bot",
            "PUBLIC_APP_URL=https://localhost:3443"
        })
class TelegramAuthIT extends IntegrationTestSupport {
    @Autowired JdbcTemplate db;

    String signed(long id) throws Exception {
        return TelegramInitDataValidatorTest.signed(
                id, Instant.now().getEpochSecond(), UUID.randomUUID().toString(), true);
    }

    @Test
    void loginCreatesUserAndNormalRefreshCookieAndSessionRotates() throws Exception {
        long id = 3000000000L + Math.abs(new Random().nextInt());
        var r = auth("telegram", Map.of("initData", signed(id)), null);
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        var b = body(r);
        assertThat(b.get("user").get("role").asText()).isEqualTo("USER");
        assertThat(cookie(r, "relodoc_refresh").isHttpOnly()).isTrue();
        mvc.perform(
                        get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + b.get("accessToken").asText()))
                .andExpect(status().isOk());
        var refreshed = auth("refresh", null, cookie(r, "relodoc_refresh"));
        assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void exactInitDataReplayDoesNotCreateAnotherSession() throws Exception {
        String raw = signed(500000001L);
        assertThat(auth("telegram", Map.of("initData", raw), null).getResponse().getStatus())
                .isEqualTo(200);
        assertThat(auth("telegram", Map.of("initData", raw), null).getResponse().getStatus())
                .isEqualTo(401);
    }

    @Test
    void forgeryCannotCreateAccount() throws Exception {
        long before = db.queryForObject("select count(*) from telegram_accounts", Long.class);
        String raw =
                signed(500000002L).replace("signature=third_party_signature", "signature=modified");
        assertThat(auth("telegram", Map.of("initData", raw), null).getResponse().getStatus())
                .isEqualTo(401);
        assertThat(db.queryForObject("select count(*) from telegram_accounts", Long.class))
                .isEqualTo(before);
    }

    @Test
    void csrfStillRequiredForNewLogin() throws Exception {
        mvc.perform(
                        post("/api/v1/auth/telegram")
                                .servletPath("/api/v1/auth/telegram")
                                .header("Origin", ORIGIN)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of("initData", signed(500000003L)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void explicitLinkPreservesEmailAccountAndCannotStealAnotherIdentity() throws Exception {
        var first = register();
        var second = register();
        long tg = 600000000L + Math.abs(new Random().nextInt());
        mvc.perform(
                        post("/api/v1/telegram/link")
                                .header("Authorization", "Bearer " + first.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsBytes(Map.of("initData", signed(tg)))))
                .andExpect(status().isOk());
        mvc.perform(
                        post("/api/v1/telegram/link")
                                .header("Authorization", "Bearer " + second.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsBytes(Map.of("initData", signed(tg)))))
                .andExpect(status().isConflict());
        var login = auth("telegram", Map.of("initData", signed(tg)), null);
        assertThat(body(login).get("user").get("id").asText()).isEqualTo(first.id().toString());
        mvc.perform(
                        delete("/api/v1/telegram/link")
                                .header("Authorization", "Bearer " + first.access()))
                .andExpect(status().isOk());
        assertThat(
                        db.queryForObject(
                                "select count(*) from telegram_accounts where user_id=?",
                                Long.class,
                                first.id()))
                .isZero();
    }

    @Test
    void telegramUserCannotAccessAdminRoutes() throws Exception {
        var login = auth("telegram", Map.of("initData", signed(500000004L)), null);
        mvc.perform(
                        get("/api/v1/admin/reviews")
                                .header(
                                        "Authorization",
                                        "Bearer " + body(login).get("accessToken").asText()))
                .andExpect(status().isForbidden());
    }

    @Test
    void disabledLinkedAccountCannotBeRecreatedOrAuthenticated() throws Exception {
        var user = register();
        long tg =
                java.util.concurrent.ThreadLocalRandom.current()
                        .nextLong(9_000_000_000L, 10_000_000_000L);
        mvc.perform(
                        post("/api/v1/telegram/link")
                                .header("Authorization", "Bearer " + user.access())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsBytes(Map.of("initData", signed(tg)))))
                .andExpect(status().isOk());
        db.update("update users set enabled=false where id=?", user.id());
        assertThat(auth("telegram", Map.of("initData", signed(tg)), null).getResponse().getStatus())
                .isEqualTo(403);
        assertThat(
                        db.queryForObject(
                                "select count(*) from telegram_accounts where telegram_user_id=?",
                                Long.class,
                                tg))
                .isEqualTo(1);
    }

    @Test
    void anExistingTechnicalLookingEmailDoesNotBlockOrCaptureTelegramLogin() throws Exception {
        long tg =
                java.util.concurrent.ThreadLocalRandom.current()
                        .nextLong(10_000_000_000L, 11_000_000_000L);
        var unrelated =
                auth(
                        "register",
                        Map.of(
                                "email",
                                "tg-" + tg + "@telegram.relodoc.invalid",
                                "password",
                                PASSWORD,
                                "displayName",
                                "Unrelated email owner"),
                        null);
        assertThat(unrelated.getResponse().getStatus()).isEqualTo(201);
        var login = auth("telegram", Map.of("initData", signed(tg)), null);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(login).get("user").get("id").asText())
                .isNotEqualTo(body(unrelated).get("user").get("id").asText());
        assertThat(body(login).get("user").get("email").asText())
                .startsWith("tg-")
                .endsWith("@telegram.relodoc.invalid")
                .isNotEqualTo("tg-" + tg + "@telegram.relodoc.invalid");
    }
}
