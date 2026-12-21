package com.relodoc.telegram;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.*;

import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.*;

class TelegramBotServiceTest {
    TelegramApi api;
    TelegramUploadService uploads;
    TelegramAccountService accounts;
    JdbcTemplate db;
    TelegramBotService bot;
    ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setup() {
        api = mock(TelegramApi.class);
        uploads = mock(TelegramUploadService.class);
        accounts = mock(TelegramAccountService.class);
        db = mock(JdbcTemplate.class);
        bot =
                new TelegramBotService(
                        new TelegramSettings(
                                TelegramInitDataValidatorTest.TOKEN,
                                "https://relodoc.test",
                                "relodoc_test_bot"),
                        api,
                        accounts,
                        uploads,
                        db);
    }

    JsonNode message(String text, String type) throws Exception {
        return json.valueToTree(
                Map.of(
                        "message",
                        Map.of(
                                "from",
                                Map.of("id", 42, "language_code", "ru"),
                                "chat",
                                Map.of("id", 42, "type", type),
                                "date",
                                Instant.now().getEpochSecond(),
                                "text",
                                text)));
    }

    @Test
    void startSendsBilingualWelcomeAndNativeButton() throws Exception {
        bot.handle(message("/start", "private"));
        verify(api).welcome(eq(42L), contains("5 маршрутов"), any());
    }

    @Test
    void groupCommandsDoNotExposeOrMutateAnything() throws Exception {
        bot.handle(message("/start", "group"));
        verifyNoInteractions(api, uploads, accounts, db);
    }

    @Test
    void cancellationDoesNotUpload() throws Exception {
        bot.handle(message("/cancel", "private"));
        verify(uploads).cancel(42);
        verify(uploads, never()).confirm(anyLong(), anyLong(), anyBoolean(), anyString());
    }

    @Test
    void unsupportedDocumentIsRejected() throws Exception {
        var n = (com.fasterxml.jackson.databind.node.ObjectNode) message("", "private");
        ((com.fasterxml.jackson.databind.node.ObjectNode) n.get("message"))
                .set(
                        "document",
                        json.valueToTree(
                                Map.of(
                                        "file_id",
                                        "file",
                                        "mime_type",
                                        "application/zip",
                                        "file_size",
                                        10)));
        bot.handle(n);
        verify(api).message(eq(42L), contains("PDF"), isNull());
        verify(uploads, never())
                .offer(anyLong(), anyLong(), anyBoolean(), anyString(), anyString(), anyString());
    }

    @Test
    void pdfOffersSelectionWithoutImmediateUpload() throws Exception {
        var n = (com.fasterxml.jackson.databind.node.ObjectNode) message("", "private");
        ((com.fasterxml.jackson.databind.node.ObjectNode) n.get("message"))
                .set(
                        "document",
                        json.valueToTree(
                                Map.of(
                                        "file_id",
                                        "file",
                                        "file_name",
                                        "proof.pdf",
                                        "mime_type",
                                        "application/pdf",
                                        "file_size",
                                        100)));
        bot.handle(n);
        verify(uploads).offer(42, 42, true, "file", "proof.pdf", "application/pdf");
        verify(uploads, never()).confirm(anyLong(), anyLong(), anyBoolean(), anyString());
    }

    @Test
    void confirmationDelegatesUsingAuthenticatedSender() throws Exception {
        var m = message("", "private").get("message");
        bot.handle(
                json.valueToTree(
                        Map.of(
                                "callback_query",
                                Map.of(
                                        "id",
                                        "cb",
                                        "from",
                                        Map.of("id", 42, "language_code", "en"),
                                        "message",
                                        m,
                                        "data",
                                        "c:abcdef"))));
        verify(uploads).confirm(42, 42, false, "abcdef");
        verify(api).call(eq("answerCallbackQuery"), anyMap());
    }

    @Test
    void foreignChatCallbackIsIgnored() throws Exception {
        var m =
                (com.fasterxml.jackson.databind.node.ObjectNode)
                        message("", "private").get("message");
        ((com.fasterxml.jackson.databind.node.ObjectNode) m.get("chat")).put("id", 99);
        bot.handle(
                json.valueToTree(
                        Map.of(
                                "callback_query",
                                Map.of(
                                        "id",
                                        "cb",
                                        "from",
                                        Map.of("id", 42),
                                        "message",
                                        m,
                                        "data",
                                        "c:abcdef"))));
        verifyNoInteractions(api, uploads);
    }

    @Test
    void deepLinksOnlyAllowKnownDestinations() {
        var s =
                new TelegramSettings(
                        TelegramInitDataValidatorTest.TOKEN,
                        "https://relodoc.test",
                        "relodoc_test_bot");
        assertThat(s.deepLink("info")).endsWith("?startapp=info");
        assertThatThrownBy(() -> s.deepLink("https://evil.test"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
