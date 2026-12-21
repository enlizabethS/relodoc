package com.relodoc.telegram;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.relodoc.common.exception.*;

import org.springframework.stereotype.Component;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Component
public class TelegramInitDataValidator {
    private final TelegramSettings settings;
    private final ObjectMapper json;
    private final Clock clock;

    public record Identity(
            long id, String name, String language, String startParam, String fingerprint) {}

    public TelegramInitDataValidator(TelegramSettings s, ObjectMapper j, Clock c) {
        settings = s;
        json = j;
        clock = c;
    }

    public Identity validate(String raw) {
        try {
            if (!settings.enabled() || raw == null || raw.length() > 16384 || raw.isBlank())
                throw new IllegalArgumentException();
            var fields = new TreeMap<String, String>();
            for (String part : raw.split("&", -1)) {
                int split = part.indexOf('=');
                if (split < 1) throw new IllegalArgumentException();
                String key = decode(part.substring(0, split)),
                        value = decode(part.substring(split + 1));
                if (!key.matches("[a-z_]+") || fields.putIfAbsent(key, value) != null)
                    throw new IllegalArgumentException();
            }
            String hash = fields.remove("hash");
            if (hash == null || !hash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException();
            String check =
                    String.join(
                            "\n",
                            fields.entrySet().stream()
                                    .map(e -> e.getKey() + "=" + e.getValue())
                                    .toList());
            byte[] secret = hmac("WebAppData".getBytes(StandardCharsets.UTF_8), settings.token());
            if (!MessageDigest.isEqual(HexFormat.of().parseHex(hash), hmac(secret, check)))
                throw new IllegalArgumentException();
            long date = Long.parseLong(fields.getOrDefault("auth_date", "0")),
                    now = clock.instant().getEpochSecond();
            if (date < now - 300 || date > now + 30) throw new IllegalArgumentException();
            var u = json.readTree(fields.getOrDefault("user", "{}"));
            if (!u.path("id").isIntegralNumber()
                    || !u.path("id").canConvertToLong()
                    || u.path("id").asLong() <= 0
                    || u.path("id").asLong() > 9007199254740991L
                    || u.path("is_bot").asBoolean()) throw new IllegalArgumentException();
            String name =
                    (u.path("first_name").asText("") + " " + u.path("last_name").asText(""))
                            .strip();
            if (name.isBlank()) name = "Telegram user";
            if (name.length() > 100) name = name.substring(0, 100);
            return new Identity(
                    u.path("id").asLong(),
                    name,
                    u.path("language_code").asText("").startsWith("ru") ? "ru" : "en",
                    fields.getOrDefault("start_param", ""),
                    hash);
        } catch (Exception e) {
            throw new ApplicationException(ErrorCode.INVALID_TOKEN);
        }
    }

    private String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    private static byte[] hmac(byte[] key, String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
    }
}
