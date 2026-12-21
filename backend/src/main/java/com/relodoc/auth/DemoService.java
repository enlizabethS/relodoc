package com.relodoc.auth;

import com.relodoc.cases.*;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.notification.NotificationService;
import com.relodoc.storage.*;
import com.relodoc.template.*;
import com.relodoc.user.*;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.time.*;
import java.util.*;

@Service
public class DemoService {
    private final UserRepository users;
    private final RequirementTemplateRepository templates;
    private final RelocationCaseRepository cases;
    private final DocumentRepository documents;
    private final DocumentReviewRepository reviews;
    private final StorageService storage;
    private final NotificationService notifications;
    private final AuthService auth;
    private final JdbcTemplate db;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final DemoCleanup cleanup;
    private final String randomPasswordHash;

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.preparation.DocumentPreCheckService preChecks;

    public DemoService(
            UserRepository users,
            RequirementTemplateRepository templates,
            RelocationCaseRepository cases,
            DocumentRepository documents,
            DocumentReviewRepository reviews,
            StorageService storage,
            NotificationService notifications,
            AuthService auth,
            JdbcTemplate db,
            Clock clock,
            PlatformTransactionManager tm,
            PasswordEncoder passwords,
            DemoCleanup cleanup) {
        this.users = users;
        this.templates = templates;
        this.cases = cases;
        this.documents = documents;
        this.reviews = reviews;
        this.storage = storage;
        this.notifications = notifications;
        this.auth = auth;
        this.db = db;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
        this.cleanup = cleanup;
        this.randomPasswordHash =
                passwords.encode(UUID.randomUUID().toString() + UUID.randomUUID());
    }

    public AuthService.Session create(UserRole role) {
        cleanup.expired();
        List<String> written = new ArrayList<>();
        try {
            return Objects.requireNonNull(
                    tx.execute(
                            status -> {
                                db.execute("SELECT pg_advisory_xact_lock(864208)");
                                Integer active =
                                        db.queryForObject(
                                                "SELECT count(DISTINCT demo_group_id) FROM users"
                                                    + " WHERE demo_expires_at>CURRENT_TIMESTAMP",
                                                Integer.class);
                                if (active != null && active >= 100)
                                    throw new ResponseStatusException(
                                            HttpStatus.TOO_MANY_REQUESTS,
                                            "Demo capacity reached. Try later.");
                                UUID group = UUID.randomUUID();
                                Instant deadline = clock.instant().plus(Duration.ofHours(2));
                                User owner =
                                        new User(
                                                "demo-" + group + "@example.test",
                                                randomPasswordHash,
                                                "Демо · Релокант",
                                                UserRole.USER);
                                owner.markDemo(group, deadline);
                                users.saveAndFlush(owner);
                                User expert =
                                        new User(
                                                "expert-" + group + "@example.test",
                                                randomPasswordHash,
                                                "Демо · Эксперт",
                                                UserRole.ADMIN);
                                expert.markDemo(group, deadline);
                                users.saveAndFlush(expert);
                                var template =
                                        templates
                                                .findById(
                                                        UUID.fromString(
                                                                "80000000-0000-4000-8000-000000000001"))
                                                .orElseThrow(
                                                        () ->
                                                                new ApplicationException(
                                                                        ErrorCode
                                                                                .RESOURCE_NOT_FOUND));
                                var c =
                                        new RelocationCase(
                                                owner, template, "JKU Linz · Демо-релокация");
                                c.configure(
                                        new CaseIntake(
                                                CaseIntake.Location.CONSULAR, true, true, true));
                                c.setPlannedSubmissionOn(LocalDate.now(clock).plusDays(21));
                                cases.saveAndFlush(c);
                                for (var item : c.getItems()) {
                                    int pos =
                                            switch (item.getStepKey() == null
                                                    ? ""
                                                    : item.getStepKey()) {
                                                case "ADMISSION" -> 2;
                                                case "FUNDING" -> 3;
                                                case "HOUSING" -> 4;
                                                case "POLICE" -> 5;
                                                case "INSURANCE" -> 6;
                                                default -> 99;
                                            };
                                    if (!item.isDocumentRequired() && item.getPhase() == 1)
                                        item.setManuallyCompleted(true);
                                    if (!item.isDocumentRequired() || pos > 6) continue;
                                    byte[] pdf = DemoPdf.create(pos);
                                    StoredFile f;
                                    try {
                                        f =
                                                storage.store(
                                                        new ByteArrayInputStream(pdf),
                                                        "application/pdf");
                                    } catch (IOException e) {
                                        throw new java.io.UncheckedIOException(e);
                                    }
                                    written.add(f.key());
                                    LocalDate expiry =
                                            item.isExpiryRequired()
                                                    ? LocalDate.now(clock)
                                                            .plusDays(pos == 5 ? 10 : 180)
                                                    : null;
                                    Document d =
                                            new Document(
                                                    item,
                                                    owner,
                                                    f.key(),
                                                    "requirement-" + pos + "-DEMO.pdf",
                                                    f.contentType(),
                                                    f.size(),
                                                    f.sha256(),
                                                    expiry);
                                    d.assignUploadRevision(item.nextDocumentRevision());
                                    if (pos == 5) d.setIssuedOn(expiry.minusMonths(3));
                                    documents.saveAndFlush(d);
                                    d.submit();
                                    documents.flush();
                                    if (pos != 3) {
                                        ReviewDecision decision =
                                                pos == 5
                                                        ? ReviewDecision.REJECTED
                                                        : ReviewDecision.APPROVED;
                                        d.review(decision);
                                        documents.flush();
                                        reviews.saveAndFlush(
                                                new DocumentReview(
                                                        d,
                                                        expert,
                                                        decision,
                                                        pos == 5
                                                                ? "Для демонстрации: на справке"
                                                                      + " отсутствует требуемый"
                                                                      + " апостиль. Приложите"
                                                                      + " легализованную копию и"
                                                                      + " перевод; дата перевода не"
                                                                      + " обновляет срок справки."
                                                                : "Демо-копия проверена. Это не"
                                                                        + " настоящий документ.",
                                                        d.getVersion(),
                                                        clock.instant()));
                                    }
                                    notifications.status(d);
                                    if (pos == 5) {
                                        byte[] revised = DemoPdf.create(52);
                                        StoredFile second;
                                        try {
                                            second =
                                                    storage.store(
                                                            new java.io.ByteArrayInputStream(
                                                                    revised),
                                                            "application/pdf");
                                        } catch (java.io.IOException e) {
                                            throw new java.io.UncheckedIOException(e);
                                        }
                                        written.add(second.key());
                                        Document replacement =
                                                new Document(
                                                        item,
                                                        owner,
                                                        second.key(),
                                                        "police-certificate-v2-DEMO.pdf",
                                                        second.contentType(),
                                                        second.size(),
                                                        second.sha256(),
                                                        expiry);
                                        replacement.assignUploadRevision(
                                                item.nextDocumentRevision());
                                        replacement.setIssuedOn(expiry.minusMonths(3));
                                        documents.saveAndFlush(replacement);
                                        replacement.submit();
                                        documents.flush();
                                        replacement.review(ReviewDecision.REJECTED);
                                        documents.flush();
                                        reviews.saveAndFlush(
                                                new DocumentReview(
                                                        replacement,
                                                        expert,
                                                        ReviewDecision.REJECTED,
                                                        "Копия читаемая, но апостиль по-прежнему"
                                                                + " отсутствует. Обновите справку с"
                                                                + " учётом даты подачи.",
                                                        replacement.getVersion(),
                                                        clock.instant()));
                                        notifications.status(replacement);
                                    }
                                }
                                c.setTravelDates(
                                        LocalDate.now(clock).plusDays(60),
                                        LocalDate.now(clock).plusDays(60));
                                c.addFamilyMember(
                                        new com.relodoc.workspace.CaseMember(
                                                c,
                                                com.relodoc.workspace.CaseMember.Role.CHILD,
                                                "Alex · Demo"));
                                c.getItems().stream()
                                        .filter(i -> "POLICE".equals(i.getStepKey()))
                                        .forEach(i -> i.markLegalization(false, true));
                                cases.flush();
                                documents
                                        .findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(
                                                c.getId())
                                        .forEach(d -> d.setPreCheck(preChecks.local(d)));
                                documents.flush();
                                return auth.issueDemo(role == UserRole.ADMIN ? expert : owner);
                            }));
        } catch (RuntimeException e) {
            for (String key : written)
                try {
                    storage.delete(key);
                } catch (IOException ignored) {
                    /* Reconciliation reclaims an orphan after its grace period. */
                }
            throw e;
        }
    }
}
