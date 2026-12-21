package com.relodoc.notification;

import com.relodoc.document.DocumentRepository;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Component
public class DocumentExpiryJob {
    private final DocumentRepository docs;
    private final NotificationRepository notifications;
    private final Clock clock;

    public DocumentExpiryJob(DocumentRepository d, NotificationRepository n, Clock c) {
        docs = d;
        notifications = n;
        clock = c;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 * * * *", zone = "UTC")
    @Transactional
    public void scan() {
        LocalDate today = LocalDate.now(clock);
        for (var d : docs.findExpiryCandidates(today.plusDays(30))) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(today, d.getExpiresOn());
            String kind = days < 0 ? "EXPIRED" : days <= 7 ? "EXPIRING_7_DAYS" : "EXPIRING_30_DAYS";
            notifications.insertIfAbsent(
                    UUID.randomUUID(),
                    d.getChecklistItem().getRelocationCase().getOwner().getId(),
                    d.getId(),
                    kind,
                    d.getExpiresOn(),
                    clock.instant());
        }
    }
}
