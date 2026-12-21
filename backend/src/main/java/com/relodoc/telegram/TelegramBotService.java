package com.relodoc.telegram;

import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class TelegramBotService {
    private final TelegramSettings settings;
    private final TelegramApi api;
    private final TelegramAccountService accounts;
    private final TelegramUploadService uploads;
    private final JdbcTemplate db;

    public TelegramBotService(
            TelegramSettings s,
            TelegramApi a,
            TelegramAccountService ac,
            TelegramUploadService u,
            JdbcTemplate db) {
        settings = s;
        api = a;
        accounts = ac;
        uploads = u;
        this.db = db;
    }

    public void handle(JsonNode update) {
        var callback = update.path("callback_query");
        var message = callback.isObject() ? callback.path("message") : update.path("message");
        var from = callback.isObject() ? callback.path("from") : message.path("from");
        long id = from.path("id").asLong(), chat = message.path("chat").path("id").asLong();
        if (id <= 0
                || chat != id
                || !message.path("chat").path("type").asText().equals("private")
                || from.path("is_bot").asBoolean()) return;
        boolean ru = from.path("language_code").asText().startsWith("ru");
        if (callback.isObject()) {
            String key = callback.path("id").asText();
            if (key.length() <= 256)
                api.call("answerCallbackQuery", Map.of("callback_query_id", key));
            String data = callback.path("data").asText();
            if (data.startsWith("a:")) uploads.select(id, chat, ru, data);
            else if (data.startsWith("c:")) uploads.confirm(id, chat, ru, data.substring(2));
            return;
        }
        if (message.path("date").asLong()
                < java.time.Instant.now().minusSeconds(3600).getEpochSecond()) return;
        String text = message.path("text").asText("");
        String command = text.split("[ @]", 2)[0];
        if (command.equals("/start") || command.equals("/help")) {
            db.update(
                    "update telegram_accounts set chat_id=?,language=? where telegram_user_id=?",
                    chat,
                    ru ? "ru" : "en",
                    id);
            api.welcome(chat, TelegramText.welcome(ru), TelegramText.menu(settings, ru));
            return;
        }
        if (command.equals("/notify_on") || command.equals("/notify_off")) {
            boolean on = command.equals("/notify_on");
            int changed =
                    db.update(
                            "update telegram_accounts set"
                                + " chat_id=?,language=?,notifications_enabled=?,notifications_since=current_timestamp"
                                + " where telegram_user_id=?",
                            chat,
                            ru ? "ru" : "en",
                            on,
                            id);
            api.message(
                    chat,
                    changed == 0
                            ? TelegramText.text(
                                    ru,
                                    "Сначала войдите через приложение или привяжите аккаунт.",
                                    "First sign in through the app or link your account.")
                            : TelegramText.text(
                                    ru,
                                    on
                                            ? "Личные уведомления включены. В чате будут появляться"
                                                  + " статусы проверок и предупреждения о сроках."
                                                  + " /notify_off — отключить."
                                            : "Уведомления отключены.",
                                    on
                                            ? "Personal notifications enabled. Review results and"
                                                  + " expiry alerts will appear here. /notify_off"
                                                  + " disables them."
                                            : "Notifications disabled."),
                    null);
            return;
        }
        if (command.equals("/cancel")) {
            uploads.cancel(id);
            api.message(
                    chat,
                    TelegramText.text(ru, "Прикрепление отменено.", "Attachment cancelled."),
                    null);
            return;
        }
        var file = message.path("document");
        String mime = file.path("mime_type").asText(),
                name = file.path("file_name").asText("document.pdf");
        if (!file.isObject()
                && message.path("photo").isArray()
                && !message.path("photo").isEmpty()) {
            file = message.path("photo").get(message.path("photo").size() - 1);
            mime = "image/jpeg";
            name = "telegram-photo.jpg";
        }
        if (file.isObject()) {
            if (!Set.of("application/pdf", "image/jpeg", "image/png").contains(mime)
                    || file.path("file_size").asLong(0) > 10485760
                    || file.path("file_id").asText().length() > 1024) {
                api.message(
                        chat,
                        TelegramText.text(
                                ru,
                                "Отправьте PDF, JPG или PNG до 10 MiB. Фото может сжиматься"
                                    + " Telegram; для качества отправляйте как файл.",
                                "Send PDF, JPG or PNG up to 10 MiB. Telegram can compress photos;"
                                    + " send as a file for original quality."),
                        null);
                return;
            }
            uploads.offer(
                    id,
                    chat,
                    ru,
                    file.path("file_id").asText(),
                    name.length() > 200 ? name.substring(0, 200) : name,
                    mime);
            return;
        }
        if (uploads.dates(id, chat, ru, text)) return;
        api.message(
                chat,
                TelegramText.text(
                        ru,
                        "Откройте приложение или отправьте PDF/фото. Файлы в чате проходят через"
                            + " Telegram; для чувствительных документов используйте загрузку в"
                            + " веб-приложении. /help — команды и помощь.",
                        "Open the app or send a PDF/photo. Chat files pass through Telegram; use"
                            + " web upload for sensitive documents. /help lists commands and"
                            + " help."),
                TelegramText.menu(settings, ru));
    }
}
