package com.relodoc.notification;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService s;

    public NotificationController(NotificationService s) {
        this.s = s;
    }

    @GetMapping
    public PageResponse<NotificationDtos.View> list(
            @CurrentUser RelodocPrincipal u,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return s.list(u.id(), page, size);
    }

    @PatchMapping("/{id}/read")
    public NotificationDtos.View read(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return s.read(u.id(), id);
    }
}
