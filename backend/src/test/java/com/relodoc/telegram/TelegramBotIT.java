package com.relodoc.telegram;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.relodoc.support.IntegrationTestSupport;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.*;

@TestPropertySource(
        properties = {
            "TELEGRAM_BOT_TOKEN=123456:ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_ab",
            "TELEGRAM_BOT_USERNAME=relodoc_test_bot",
            "PUBLIC_APP_URL=https://localhost:3443"
        })
class TelegramBotIT extends IntegrationTestSupport {
    @Autowired TelegramAccountService accounts;
    @Autowired TelegramUploadService uploads;
    @Autowired TelegramWorker worker;
    @Autowired JdbcTemplate db;
    @MockitoBean TelegramApi api;

    long link(Session user) throws Exception {
        long tg =
                java.util.concurrent.ThreadLocalRandom.current()
                        .nextLong(8_000_000_000L, 9_000_000_000L);
        accounts.link(
                user.id(),
                TelegramInitDataValidatorTest.signed(
                        tg, Instant.now().getEpochSecond(), UUID.randomUUID().toString(), false));
        return tg;
    }

    String offer(long tg) {
        uploads.offer(tg, tg, true, "mock-file-id", "passport.pdf", "application/pdf");
        return db.queryForObject(
                "select id from telegram_uploads where telegram_user_id=?", String.class, tg);
    }

    String callback(String id, String item) {
        return "a:" + id + ":" + item.replace("-", "");
    }

    byte[] pdf() throws Exception {
        try (var doc = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            var page = new PDPage();
            doc.addPage(page);
            try (var stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                stream.showText("Passport supporting evidence. Fictional test document only.");
                stream.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void confirmedChatUploadUsesRealStorageVersionAndPrecheckAndDuplicateDoesNotUploadAgain()
            throws Exception {
        var user = register();
        var c = createCase(user);
        long tg = link(user);
        String id = offer(tg);
        String item = c.get("items").get(0).get("id").asText();
        uploads.select(tg, tg, true, callback(id, item));
        assertThat(uploads.dates(tg, tg, true, "- 2099-01-01")).isTrue();
        when(api.download("mock-file-id")).thenReturn(pdf());
        uploads.confirm(tg, tg, true, id);
        UUID document =
                db.queryForObject(
                        "select document_id from telegram_uploads where id=? and state='IMPORTED'",
                        UUID.class,
                        id);
        assertThat(document).isNotNull();
        assertThat(
                        db.queryForObject(
                                "select upload_revision from documents where id=?",
                                Integer.class,
                                document))
                .isEqualTo(1);
        assertThat(
                        db.queryForObject(
                                "select status from documents where id=?", String.class, document))
                .isEqualTo("DRAFT");
        mvc.perform(
                        get("/api/v1/documents/" + document + "/pre-check")
                                .header("Authorization", "Bearer " + user.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.report.usable").value(true));
        uploads.confirm(tg, tg, true, id);
        verify(api, times(1)).download("mock-file-id");
        assertThat(
                        db.queryForObject(
                                "select count(*) from documents where checklist_item_id=?",
                                Long.class,
                                UUID.fromString(item)))
                .isEqualTo(1);
    }

    @Test
    void foreignChecklistStepCannotReceiveAChatFile() throws Exception {
        var owner = register();
        var other = register();
        createCase(owner);
        var foreign = createCase(other);
        long tg = link(owner);
        String id = offer(tg);
        assertThatThrownBy(
                        () ->
                                uploads.select(
                                        tg,
                                        tg,
                                        true,
                                        callback(
                                                id,
                                                foreign.get("items").get(0).get("id").asText())))
                .isInstanceOf(NoSuchElementException.class);
        assertThat(
                        db.queryForObject(
                                "select state from telegram_uploads where id=?", String.class, id))
                .isEqualTo("CHOOSING");
        verify(api, never()).download(anyString());
    }

    @Test
    void badDatesLeaveSelectionEditableAndDoNotDownload() throws Exception {
        var user = register();
        var c = createCase(user);
        long tg = link(user);
        String id = offer(tg);
        uploads.select(tg, tg, false, callback(id, c.get("items").get(0).get("id").asText()));
        assertThat(uploads.dates(tg, tg, false, "not a date")).isTrue();
        assertThat(
                        db.queryForObject(
                                "select state from telegram_uploads where id=?", String.class, id))
                .isEqualTo("DATES");
        verify(api, never()).download(anyString());
    }

    UUID notification(Session user) throws Exception {
        var c = createCase(user);
        var doc =
                body(
                        upload(
                                user,
                                c.get("items").get(0).get("id").asText(),
                                pdf(),
                                "application/pdf"));
        UUID n = UUID.randomUUID();
        db.update(
                "insert into notifications(id,user_id,document_id,kind,expires_on,created_at)"
                        + " values (?,?,?,'EXPIRING_7_DAYS',current_date+7,current_timestamp)",
                n,
                user.id(),
                UUID.fromString(doc.get("id").asText()));
        return n;
    }

    @Test
    void optInNotificationIsRecordedAndNotSentTwice() throws Exception {
        var user = register();
        long tg = link(user);
        db.update(
                "update telegram_accounts set notifications_enabled=true,chat_id=? where"
                        + " telegram_user_id=?",
                tg,
                tg);
        UUID n = notification(user);
        worker.notifications();
        assertThat(
                        db.queryForObject(
                                "select sent_at from telegram_deliveries where notification_id=?",
                                java.sql.Timestamp.class,
                                n))
                .isNotNull();
        worker.notifications();
        verify(api, times(1)).message(eq(tg), contains("сроки"), any());
    }

    @Test
    void disabledNotificationsNeverSendPrivateUpdates() throws Exception {
        var user = register();
        long tg = link(user);
        notification(user);
        worker.notifications();
        verify(api, never()).message(eq(tg), anyString(), any());
    }

    @Test
    void providerFailureSchedulesBoundedRetryWithoutMarkingSent() throws Exception {
        var user = register();
        long tg = link(user);
        db.update(
                "update telegram_accounts set notifications_enabled=true,chat_id=? where"
                        + " telegram_user_id=?",
                tg,
                tg);
        UUID n = notification(user);
        doThrow(new TelegramApi.Failure(503)).when(api).message(eq(tg), anyString(), any());
        worker.notifications();
        assertThat(
                        db.queryForObject(
                                "select attempts from telegram_deliveries where notification_id=?",
                                Integer.class,
                                n))
                .isEqualTo(1);
        assertThat(
                        db.queryForObject(
                                "select sent_at from telegram_deliveries where notification_id=?",
                                java.sql.Timestamp.class,
                                n))
                .isNull();
        verify(api, times(1)).message(eq(tg), anyString(), any());
    }

    @Test
    void reenabledSubscriptionDoesNotSendPreviouslyQueuedAlerts() throws Exception {
        var user = register();
        long tg = link(user);
        db.update(
                "update telegram_accounts set notifications_enabled=true,chat_id=? where"
                    + " telegram_user_id=?",
                tg,
                tg);
        UUID n = notification(user);
        doThrow(new TelegramApi.Failure(503)).when(api).message(eq(tg), anyString(), any());
        worker.notifications();
        db.update(
                "update telegram_accounts set notifications_since=current_timestamp where"
                    + " telegram_user_id=?",
                tg);
        db.update(
                "update telegram_deliveries set next_attempt_at=current_timestamp where"
                    + " notification_id=?",
                n);
        clearInvocations(api);
        worker.notifications();
        verify(api, never()).message(eq(tg), anyString(), any());
    }
}
