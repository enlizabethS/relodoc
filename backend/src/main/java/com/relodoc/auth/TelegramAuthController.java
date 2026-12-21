package com.relodoc.auth;

import com.relodoc.auth.dto.TokenResponse;
import com.relodoc.telegram.TelegramAccountService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.web.bind.annotation.*;

@RestController
public class TelegramAuthController {
    @io.swagger.v3.oas.annotations.media.Schema(name = "TelegramLoginRequest")
    public record Request(@NotBlank @Size(max = 16384) String initData) {
        @Override
        public String toString() {
            return "TelegramRequest[REDACTED]";
        }
    }

    private final TelegramAccountService telegram;
    private final AuthController cookies;

    public TelegramAuthController(TelegramAccountService t, AuthController c) {
        telegram = t;
        cookies = c;
    }

    @PostMapping("/api/v1/auth/telegram")
    public TokenResponse login(@Valid @RequestBody Request body, HttpServletResponse response) {
        return cookies.respond(telegram.login(body.initData()), response);
    }
}
