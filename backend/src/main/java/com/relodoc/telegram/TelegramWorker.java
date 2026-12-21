package com.relodoc.telegram;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.*;

import javax.sql.DataSource;

@Component
public class TelegramWorker {
    private final TelegramSettings settings;
    private final TelegramApi api;
    private final TelegramBotService bot;
    private final JdbcTemplate db;
    private final DataSource source;

    public TelegramWorker(
            TelegramSettings s,
            TelegramApi a,
            TelegramBotService b,
            JdbcTemplate db,
            DataSource ds) {
        settings = s;
        api = a;
        bot = b;
        this.db = db;
        source = ds;
    }

    @Scheduled(fixedDelayString = "${app.telegram.poll-delay:PT3S}", initialDelayString = "PT15S")
    public void tick() {
        if (!settings.enabled()) return;
        try (var connection = source.getConnection();
                var statement = connection.createStatement()) {
            try (var lock = statement.executeQuery("select pg_try_advisory_lock(13802013)")) {
                lock.next();
                if (!lock.getBoolean(1)) return;
            }
            try {
                long offset =
                        db.queryForObject(
                                "select next_offset from telegram_bot_state where id=1",
                                Long.class);
                var updates =
                        api.call(
                                "getUpdates",
                                Map.of(
                                        "offset",
                                        offset,
                                        "limit",
                                        10,
                                        "timeout",
                                        10,
                                        "allowed_updates",
                                        List.of("message", "callback_query")));
                for (var update : updates) {
                    long id = update.path("update_id").asLong(-1);
                    if (id < offset) continue;
                    try {
                        bot.handle(update);
                    } catch (TelegramApi.Failure e) {
                        if (e.code() != 403 && e.code() != 400) throw e;
                    } catch (RuntimeException e) {
                        org.slf4j.LoggerFactory.getLogger(getClass())
                                .warn("Telegram update rejected; no payload logged");
                    }
                    db.update("update telegram_bot_state set next_offset=? where id=1", id + 1);
                }
                notifications();
                db.update(
                        "delete from telegram_uploads where expires_at<current_timestamp and (state"
                            + " <> 'IMPORTING' or expires_at<current_timestamp-interval '1 day')");
                db.update("delete from telegram_login_nonces where expires_at<current_timestamp");
            } finally {
                statement.execute("select pg_advisory_unlock(13802013)");
            }
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(getClass())
                    .warn(
                            "Telegram transport unavailable; polling will retry"
                                    + " (credentials/payload redacted)");
        }
    }

    void notifications() {
        db.update(
                "insert into telegram_deliveries(notification_id,telegram_user_id,next_attempt_at)"
                    + " select n.id,a.telegram_user_id,current_timestamp from notifications n join"
                    + " telegram_accounts a on a.user_id=n.user_id join users u on u.id=n.user_id"
                    + " where a.notifications_enabled and a.chat_id is not null and u.enabled and"
                    + " u.demo_group_id is null and n.created_at>=a.notifications_since and n.kind"
                    + " <> 'DOCUMENT_UNDER_REVIEW' on conflict do nothing");
        var rows =
                db.queryForList(
                        "select d.notification_id,d.telegram_user_id,a.chat_id,a.language,n.kind"
                            + " from telegram_deliveries d join telegram_accounts a on"
                            + " a.telegram_user_id=d.telegram_user_id join notifications n on"
                            + " n.id=d.notification_id join users u on u.id=a.user_id where"
                            + " d.sent_at is null and d.attempts<8 and"
                            + " d.next_attempt_at<=current_timestamp and a.notifications_enabled"
                            + " and n.created_at>=a.notifications_since and u.enabled order by"
                            + " d.next_attempt_at limit 10");
        for (var row : rows) {
            UUID n = (UUID) row.get("notification_id");
            long tg = ((Number) row.get("telegram_user_id")).longValue();
            boolean ru = row.get("language").equals("ru");
            String kind = (String) row.get("kind");
            String message =
                    switch (kind) {
                        case "DOCUMENT_APPROVED" ->
                                TelegramText.text(
                                        ru,
                                        "Эксперт одобрил ваш документ. Подробности в Relodoc.",
                                        "An expert approved your document. Details in Relodoc.");
                        case "DOCUMENT_REJECTED" ->
                                TelegramText.text(
                                        ru,
                                        "Эксперт оставил замечания к документу. Откройте Relodoc.",
                                        "An expert left feedback on a document. Open Relodoc.");
                        default ->
                                TelegramText.text(
                                        ru,
                                        "Проверьте сроки документов: есть истёкшая или скоро"
                                                + " истекающая справка. Подробности в Relodoc.",
                                        "Check your document dates: an item has expired or is"
                                                + " expiring soon. Details in Relodoc.");
                    };
            try {
                api.message(
                        ((Number) row.get("chat_id")).longValue(),
                        message,
                        TelegramText.menu(settings, ru));
                db.update(
                        "update telegram_deliveries set sent_at=current_timestamp where"
                                + " notification_id=? and telegram_user_id=?",
                        n,
                        tg);
            } catch (TelegramApi.Failure e) {
                if (e.code() == 403)
                    db.update(
                            "update telegram_accounts set notifications_enabled=false where"
                                    + " telegram_user_id=?",
                            tg);
                db.update(
                        "update telegram_deliveries set"
                            + " attempts=attempts+1,next_attempt_at=current_timestamp+interval '15"
                            + " minutes' where notification_id=? and telegram_user_id=?",
                        n,
                        tg);
            }
        }
    }
}
