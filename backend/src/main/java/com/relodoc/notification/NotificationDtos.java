package com.relodoc.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class NotificationDtos {
    private NotificationDtos() {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "NotificationDtosView")
    public record View(
            UUID id,
            UUID documentId,
            NotificationKind kind,
            LocalDate expiresOn,
            Long documentVersion,
            Instant readAt,
            Instant createdAt) {}
}
