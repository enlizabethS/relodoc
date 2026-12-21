package com.relodoc.auth;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.junit.jupiter.api.Test;

import java.util.*;

class RefreshTokenRotationIT extends IntegrationTestSupport {
    @Test
    void replayRevokesCommittedDescendant() throws Exception {
        var s = register();
        var first = auth("refresh", null, s.refresh());
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        var child = cookie(first, "relodoc_refresh");
        assertThat(child.getValue()).isNotEqualTo(s.refresh().getValue());
        assertThat(body(first).has("refreshToken")).isFalse();
        assertThat(first.getResponse().getHeaders("Set-Cookie").toString()).contains("HttpOnly");
        var replay = auth("refresh", null, s.refresh());
        assertThat(replay.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(replay).get("code").asText()).isEqualTo("TOKEN_REUSED");
        assertThat(auth("refresh", null, child).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void logoutRevokesAndClearsCookie() throws Exception {
        var s = register();
        var r = auth("logout", null, s.refresh());
        assertThat(r.getResponse().getStatus()).isEqualTo(204);
        assertThat(r.getResponse().getHeaders("Set-Cookie").toString()).contains("Max-Age=0");
        assertThat(auth("refresh", null, s.refresh()).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void refreshCannotAuthenticateBusinessApi() throws Exception {
        var s = register();
        mvc.perform(
                        get("/api/v1/dashboard")
                                .header("Authorization", "Bearer " + s.refresh().getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void simultaneousRotationRevokesTheWinningChildOnReplay() throws Exception {
        var session = register();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> auth("refresh", null, session.refresh()));
            var second = pool.submit(() -> auth("refresh", null, session.refresh()));
            var a = first.get(20, java.util.concurrent.TimeUnit.SECONDS);
            var b = second.get(20, java.util.concurrent.TimeUnit.SECONDS);
            assertThat(List.of(a.getResponse().getStatus(), b.getResponse().getStatus()))
                    .containsExactlyInAnyOrder(200, 401);
            var winner = a.getResponse().getStatus() == 200 ? a : b;
            assertThat(
                            auth("refresh", null, cookie(winner, "relodoc_refresh"))
                                    .getResponse()
                                    .getStatus())
                    .isEqualTo(401);
        }
    }
}
