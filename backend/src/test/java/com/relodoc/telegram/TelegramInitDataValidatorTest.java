package com.relodoc.telegram;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.relodoc.common.exception.ApplicationException;

import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

class TelegramInitDataValidatorTest {
    static final String TOKEN = "123456:ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_ab";
    static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

    private TelegramInitDataValidator validator() {
        return new TelegramInitDataValidator(
                new TelegramSettings(TOKEN, "https://relodoc.test", "relodoc_test_bot"),
                new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static String signed(long id, long time, String query, boolean signature) throws Exception {
        var data = new TreeMap<String, String>();
        data.put("auth_date", String.valueOf(time));
        data.put("query_id", query);
        data.put("user", "{\"id\":" + id + ",\"first_name\":\"Анна\",\"language_code\":\"ru\"}");
        if (signature) data.put("signature", "third_party_signature");
        return sign(data);
    }

    static String sign(Map<String, String> data) throws Exception {
        String check =
                String.join(
                        "\n",
                        new TreeMap<>(data)
                                .entrySet().stream()
                                        .map(e -> e.getKey() + "=" + e.getValue())
                                        .toList());
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec("WebAppData".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] secret = m.doFinal(TOKEN.getBytes(StandardCharsets.UTF_8));
        m.init(new SecretKeySpec(secret, "HmacSHA256"));
        String hash = HexFormat.of().formatHex(m.doFinal(check.getBytes(StandardCharsets.UTF_8)));
        var copy = new TreeMap<>(data);
        copy.put("hash", hash);
        return String.join(
                "&",
                copy.entrySet().stream()
                        .map(
                                e ->
                                        URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)
                                                + "="
                                                + URLEncoder.encode(
                                                        e.getValue(), StandardCharsets.UTF_8))
                        .toList());
    }

    @Test
    void verifiesAndDecodesUnicode() throws Exception {
        var i = validator().validate(signed(42, NOW.getEpochSecond(), "q+value", false));
        assertThat(i.id()).isEqualTo(42);
        assertThat(i.name()).isEqualTo("Анна");
        assertThat(i.language()).isEqualTo("ru");
    }

    @Test
    void includesNewSignatureFieldInHmac() throws Exception {
        assertThat(validator().validate(signed(42, NOW.getEpochSecond(), "q", true)).id())
                .isEqualTo(42);
    }

    @Test
    void rejectsModifiedPayload() throws Exception {
        String raw =
                signed(42, NOW.getEpochSecond(), "original", false).replace("original", "modified");
        assertThatThrownBy(() -> validator().validate(raw))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void rejectsStaleData() throws Exception {
        String raw = signed(42, NOW.minusSeconds(301).getEpochSecond(), "q", false);
        assertThatThrownBy(() -> validator().validate(raw))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void rejectsFutureData() throws Exception {
        String raw = signed(42, NOW.plusSeconds(31).getEpochSecond(), "q", false);
        assertThatThrownBy(() -> validator().validate(raw))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void rejectsDuplicateFields() throws Exception {
        String raw = signed(42, NOW.getEpochSecond(), "q", false) + "&auth_date=0";
        assertThatThrownBy(() -> validator().validate(raw))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void rejectsMalformedEncoding() {
        assertThatThrownBy(() -> validator().validate("user=%GG&hash=invalid"))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void rejectsMissingUser() throws Exception {
        String raw = sign(Map.of("auth_date", String.valueOf(NOW.getEpochSecond())));
        assertThatThrownBy(() -> validator().validate(raw))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void disabledConfigurationNeverAuthenticates() {
        var v =
                new TelegramInitDataValidator(
                        new TelegramSettings("", "", ""), new ObjectMapper(), Clock.systemUTC());
        assertThatThrownBy(() -> v.validate("auth_date=1"))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void refusesTokenWithInsecureMiniAppOrigin() {
        assertThatThrownBy(
                        () ->
                                new TelegramSettings(
                                        TOKEN, "http://example.test", "relodoc_test_bot"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
