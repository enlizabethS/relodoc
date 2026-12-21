package com.relodoc.workspace;

import com.relodoc.document.DocumentController;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.UUID;

@io.swagger.v3.oas.annotations.security.SecurityRequirements
@RestController
@RequestMapping("/api/v1/shared")
public class GuestReadController {
    private final ShareService service;

    public GuestReadController(ShareService s) {
        service = s;
    }

    @GetMapping("/case")
    public ResponseEntity<ShareDtos.Shared> read(
            @RequestHeader(value = "X-Share-Token", required = false) String token) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, private")
                .header("Referrer-Policy", "no-referrer")
                .header("X-Robots-Tag", "noindex, nofollow, noarchive")
                .body(service.read(token));
    }

    @GetMapping("/documents/{id}/content")
    public ResponseEntity<InputStreamResource> content(
            @RequestHeader(value = "X-Share-Token", required = false) String token,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean download)
            throws IOException {
        return DocumentController.response(service.content(token, id), download);
    }
}
