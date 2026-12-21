package com.relodoc.telegram;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
public class TelegramSettings {
    private final String token, appUrl, username;

    public TelegramSettings(
            @Value("${TELEGRAM_BOT_TOKEN:}") String token,
            @Value("${PUBLIC_APP_URL:}") String url,
            @Value("${TELEGRAM_BOT_USERNAME:}") String username) {
        this.token = token.strip();
        this.appUrl = url.strip();
        this.username = username.strip().replaceFirst("^@", "");
        if (!this.token.isEmpty()
                && (!this.token.matches("[0-9]{5,20}:[A-Za-z0-9_-]{20,100}")
                        || !validUrl(this.appUrl)
                        || !this.username.matches("[A-Za-z0-9_]{5,32}")))
            throw new IllegalArgumentException(
                    "Telegram requires a valid token, username and HTTPS PUBLIC_APP_URL");
    }

    private boolean validUrl(String s) {
        try {
            var u = URI.create(s);
            return "https".equals(u.getScheme())
                    && u.getHost() != null
                    && u.getUserInfo() == null
                    && u.getQuery() == null
                    && u.getFragment() == null
                    && (u.getPath().isEmpty() || u.getPath().equals("/"));
        } catch (Exception e) {
            return false;
        }
    }

    public boolean enabled() {
        return !token.isEmpty();
    }

    public String token() {
        return token;
    }

    public String appUrl() {
        return appUrl.replaceAll("/$", "") + "/telegram";
    }

    public String deepLink(String target) {
        if (!java.util.Set.of("cases", "info", "calculator", "dashboard").contains(target))
            throw new IllegalArgumentException();
        return "https://t.me/" + username + "?startapp=" + target;
    }

    @Override
    public String toString() {
        return "TelegramSettings[token=REDACTED]";
    }
}
