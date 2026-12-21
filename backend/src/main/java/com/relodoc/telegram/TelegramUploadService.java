package com.relodoc.telegram;

import com.relodoc.checklist.ChecklistItemRepository;
import com.relodoc.document.*;
import com.relodoc.preparation.PreparationService;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.time.*;
import java.util.*;

@Service
public class TelegramUploadService {
    private final JdbcTemplate db;
    private final TelegramApi api;
    private final TelegramAccountService accounts;
    private final PreparationService preparation;
    private final ChecklistItemRepository items;
    private final DocumentService documents;
    private final TransactionTemplate tx;
    private final Clock clock;

    public TelegramUploadService(
            JdbcTemplate db,
            TelegramApi a,
            TelegramAccountService ac,
            PreparationService p,
            ChecklistItemRepository i,
            DocumentService d,
            PlatformTransactionManager tm,
            Clock c) {
        this.db = db;
        api = a;
        accounts = ac;
        preparation = p;
        items = i;
        documents = d;
        tx = new TransactionTemplate(tm);
        clock = c;
    }

    public void offer(
            long telegram, long chat, boolean ru, String fileId, String name, String mime) {
        UUID owner = accounts.owner(telegram);
        if (owner == null) {
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Сначала откройте приложение и войдите или привяжите веб-аккаунт.",
                            "First open the app and sign in or link your web account."),
                    null);
            return;
        }
        var choices =
                preparation.dashboard(owner).stream()
                        .flatMap(
                                c ->
                                        c.relocationCase().items().stream()
                                                .filter(
                                                        i ->
                                                                i.documentRequired()
                                                                        && i.unmetDependencyPositions()
                                                                                .isEmpty())
                                                .map(i -> Map.entry(c.relocationCase().title(), i)))
                        .limit(8)
                        .toList();
        if (choices.isEmpty()) {
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Нет доступных шагов. Создайте кейс или завершите предыдущие действия в"
                                    + " приложении.",
                            "No eligible steps. Create a case or complete prerequisite actions in"
                                    + " the app."),
                    null);
            return;
        }
        String pending = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        db.update(
                "delete from telegram_uploads where telegram_user_id=? and state <> 'IMPORTING'",
                telegram);
        db.update(
                "insert into"
                    + " telegram_uploads(id,telegram_user_id,file_id,file_name,mime_type,state,expires_at)"
                    + " values (?,?,?,?,?,'CHOOSING',?)",
                pending,
                telegram,
                fileId,
                name,
                mime,
                java.sql.Timestamp.from(clock.instant().plusSeconds(900)));
        var rows =
                choices.stream()
                        .map(
                                e ->
                                        List.of(
                                                Map.of(
                                                        "text",
                                                        cut(
                                                                e.getKey()
                                                                        + " · "
                                                                        + title(e.getValue(), ru),
                                                                60),
                                                        "callback_data",
                                                        "a:"
                                                                + pending
                                                                + ":"
                                                                + e.getValue()
                                                                        .id()
                                                                        .toString()
                                                                        .replace("-", ""))))
                        .toList();
        api.message(
                chat,
                TelegramText.text(
                        ru,
                        "К какому шагу прикрепить файл? До подтверждения файл не сохраняется в"
                            + " Relodoc. Показаны первые 8 доступных шагов; остальные доступны в"
                            + " приложении. Выбор действует 15 минут.",
                        "Which step should receive this file? Nothing is saved to Relodoc before"
                            + " confirmation. The first 8 eligible steps are shown; use the app for"
                            + " others. Selection expires in 15 minutes."),
                Map.of("inline_keyboard", rows));
    }

    public void select(long telegram, long chat, boolean ru, String callback) {
        String[] p = callback.split(":");
        if (p.length != 3
                || !p[0].equals("a")
                || !p[1].matches("[a-f0-9]{24}")
                || !p[2].matches("[a-f0-9]{32}")) return;
        String v = p[2];
        UUID item =
                UUID.fromString(
                        v.substring(0, 8)
                                + "-"
                                + v.substring(8, 12)
                                + "-"
                                + v.substring(12, 16)
                                + "-"
                                + v.substring(16, 20)
                                + "-"
                                + v.substring(20));
        UUID owner = accounts.owner(telegram);
        if (owner == null) return;
        boolean selected =
                tx.execute(
                        s -> {
                            var i = items.findOwned(item, owner).orElseThrow();
                            preparation.checkDependencies(i);
                            if (!i.isDocumentRequired()) throw new IllegalArgumentException();
                            return db.update(
                                            "update telegram_uploads set item_id=?,state='DATES'"
                                                    + " where id=? and telegram_user_id=? and"
                                                    + " state='CHOOSING' and expires_at>?",
                                            item,
                                            p[1],
                                            telegram,
                                            java.sql.Timestamp.from(clock.instant()))
                                    == 1;
                        });
        if (!selected) {
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Выбор истёк или уже обработан. Отправьте файл ещё раз.",
                            "Selection expired or was already processed. Send the file again."),
                    null);
            return;
        }
        api.message(
                chat,
                TelegramText.text(
                        ru,
                        "Укажите дату выдачи и срок действия: YYYY-MM-DD YYYY-MM-DD. Для"
                            + " отсутствующей даты используйте - (например: - 2030-12-31). Дата"
                            + " выдачи нужна для правила свежести. Если срок обязателен, его нельзя"
                            + " пропустить. После этого появится отдельное подтверждение загрузки.",
                        "Enter issue and expiry dates: YYYY-MM-DD YYYY-MM-DD. Use - for an absent"
                            + " date (example: - 2030-12-31). The issue date is used for freshness"
                            + " rules. Required expiry cannot be omitted. An explicit upload"
                            + " confirmation follows."),
                null);
    }

    public boolean dates(long telegram, long chat, boolean ru, String text) {
        var rows =
                db.queryForList(
                        "select id,item_id from telegram_uploads where telegram_user_id=? and"
                            + " state='DATES' and expires_at>? order by expires_at desc limit 1",
                        telegram,
                        java.sql.Timestamp.from(clock.instant()));
        if (rows.isEmpty()) return false;
        try {
            String[] a = text.strip().split("\\s+");
            if (a.length != 2) throw new IllegalArgumentException();
            LocalDate issued = a[0].equals("-") ? null : LocalDate.parse(a[0]),
                    expiry = a[1].equals("-") ? null : LocalDate.parse(a[1]);
            if (issued != null && issued.isAfter(LocalDate.now(clock))
                    || issued != null && expiry != null && expiry.isBefore(issued))
                throw new IllegalArgumentException();
            var row = rows.getFirst();
            boolean required =
                    tx.execute(
                            s ->
                                    items.findOwned(
                                                    (UUID) row.get("item_id"),
                                                    accounts.owner(telegram))
                                            .orElseThrow()
                                            .isExpiryRequired());
            if (required && expiry == null && issued == null) throw new IllegalArgumentException();
            db.update(
                    "update telegram_uploads set issued_on=?,expires_on=?,state='CONFIRM' where"
                            + " id=? and state='DATES'",
                    issued,
                    expiry,
                    row.get("id"));
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Даты сохранены. Подтвердите перенос файла в ваш кейс. Он пройдёт"
                                + " локальную автопроверку; экспертная проверка не запрашивается"
                                + " автоматически.",
                            "Dates saved. Confirm importing the file into your case. A local"
                                    + " pre-check will run; expert review is not requested"
                                    + " automatically."),
                    Map.of(
                            "inline_keyboard",
                            List.of(
                                    List.of(
                                            Map.of(
                                                    "text",
                                                    TelegramText.text(
                                                            ru,
                                                            "Прикрепить и проверить",
                                                            "Attach and pre-check"),
                                                    "callback_data",
                                                    "c:" + row.get("id"))))));
        } catch (RuntimeException e) {
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Проверьте даты. Формат: YYYY-MM-DD YYYY-MM-DD, либо - для"
                                    + " отсутствующей даты. Дата выдачи не может быть в будущем.",
                            "Check dates. Use YYYY-MM-DD YYYY-MM-DD, or - for an absent date. Issue"
                                    + " date cannot be in the future."),
                    null);
        }
        return true;
    }

    public void confirm(long telegram, long chat, boolean ru, String id) {
        if (!id.matches("[a-f0-9]{24}")) return;
        var row =
                tx.execute(
                        s -> {
                            var list =
                                    db.queryForList(
                                            "select * from telegram_uploads where id=? and"
                                                    + " telegram_user_id=? and state='CONFIRM' and"
                                                    + " expires_at>? for update",
                                            id,
                                            telegram,
                                            java.sql.Timestamp.from(clock.instant()));
                            if (list.isEmpty()) return null;
                            db.update(
                                    "update telegram_uploads set state='IMPORTING' where id=?", id);
                            return list.getFirst();
                        });
        if (row == null) {
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Запрос истёк или уже обработан. Проверьте кейс в приложении перед"
                                    + " повторной отправкой.",
                            "Request expired or was already processed. Check your case before"
                                    + " resending."),
                    null);
            return;
        }
        try {
            UUID owner = accounts.owner(telegram);
            if (owner == null) throw new IllegalStateException();
            byte[] bytes = api.download((String) row.get("file_id"));
            var d =
                    documents.uploadPrepared(
                            owner,
                            (UUID) row.get("item_id"),
                            new Bytes(
                                    (String) row.get("file_name"),
                                    (String) row.get("mime_type"),
                                    bytes),
                            date(row.get("expires_on")),
                            date(row.get("issued_on")));
            db.update(
                    "update telegram_uploads set state='IMPORTED',document_id=? where id=?",
                    d.id(),
                    id);
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Файл прикреплён. Локальная автопроверка завершена; откройте карточку"
                                    + " для отчёта, сроков и отметок апостиля/перевода.",
                            "File attached. Local pre-check completed; open the card for findings,"
                                    + " expiry and apostille/translation marks."),
                    null);
        } catch (Exception e) {
            db.update(
                    "update telegram_uploads set state='FAILED' where id=? and state='IMPORTING'",
                    id);
            api.message(
                    chat,
                    TelegramText.text(
                            ru,
                            "Прикрепление не удалось. Проверьте кейс перед повторной отправкой: шаг"
                                + " мог быть заблокирован, дата не подходит или формат/размер файла"
                                + " не поддерживается.",
                            "Attachment failed. Check your case before resending: prerequisites,"
                                    + " dates, file format or size may need attention."),
                    null);
        }
    }

    public void cancel(long telegram) {
        db.update(
                "delete from telegram_uploads where telegram_user_id=? and state <> 'IMPORTING'",
                telegram);
    }

    private LocalDate date(Object d) {
        return d == null ? null : ((java.sql.Date) d).toLocalDate();
    }

    private String title(com.relodoc.checklist.ChecklistDtos.View item, boolean ru) {
        String localized = ru ? item.localization().ru().title() : item.localization().en().title();
        return localized.isBlank() ? item.title() : localized;
    }

    private String cut(String s, int n) {
        return s.length() > n ? s.substring(0, n) : s;
    }

    private record Bytes(String name, String mime, byte[] content) implements MultipartFile {
        public String getName() {
            return "file";
        }

        public String getOriginalFilename() {
            return name;
        }

        public String getContentType() {
            return mime;
        }

        public boolean isEmpty() {
            return content.length == 0;
        }

        public long getSize() {
            return content.length;
        }

        public byte[] getBytes() {
            return content.clone();
        }

        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        public void transferTo(File dest) throws IOException {
            java.nio.file.Files.write(dest.toPath(), content);
        }
    }
}
