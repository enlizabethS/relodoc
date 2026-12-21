package com.relodoc.telegram;

import com.relodoc.auth.TelegramAuthController;
import com.relodoc.security.*;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/telegram")
public class TelegramController {
    private final TelegramAccountService accounts;
    private final TelegramSettings settings;

    public TelegramController(TelegramAccountService a, TelegramSettings s) {
        accounts = a;
        settings = s;
    }

    @PostMapping("/link")
    public void link(
            @CurrentUser RelodocPrincipal user,
            @Valid @RequestBody TelegramAuthController.Request body) {
        accounts.link(user.id(), body.initData());
    }

    @DeleteMapping("/link")
    public void unlink(@CurrentUser RelodocPrincipal user) {
        accounts.disconnect(user.id());
    }

    @GetMapping("/status")
    public Map<String, Object> status(@CurrentUser RelodocPrincipal user) {
        return Map.of("enabled", settings.enabled());
    }
}
