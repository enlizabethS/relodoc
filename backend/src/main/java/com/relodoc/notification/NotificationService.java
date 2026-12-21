package com.relodoc.notification;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.document.Document;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
@Transactional
public class NotificationService {
    private final NotificationRepository repo;
    private final Clock clock;

    public NotificationService(NotificationRepository r, Clock c) {
        repo = r;
        clock = c;
    }

    private NotificationDtos.View view(Notification n) {
        return new NotificationDtos.View(
                n.getId(),
                n.getDocument().getId(),
                n.getKind(),
                n.getExpiresOn(),
                n.getDocumentVersion(),
                n.getReadAt(),
                n.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDtos.View> list(UUID user, int page, int size) {
        return PageResponse.from(
                repo.findVisible(user, PageResponse.request(page, size)).map(this::view));
    }

    public NotificationDtos.View read(UUID user, UUID id) {
        var n =
                repo.findVisibleOwned(id, user)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        n.markRead(clock.instant());
        return view(n);
    }

    public void status(Document d) {
        repo.save(
                Notification.status(
                        d.getChecklistItem().getRelocationCase().getOwner(),
                        d,
                        NotificationKind.valueOf("DOCUMENT_" + d.getStatus().name()),
                        d.getVersion(),
                        clock.instant()));
    }
}
