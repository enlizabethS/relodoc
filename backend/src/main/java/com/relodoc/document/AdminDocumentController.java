package com.relodoc.document;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import jakarta.validation.Valid;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/documents")
public class AdminDocumentController {
    private final DocumentService s;

    @org.springframework.beans.factory.annotation.Autowired
    private com.relodoc.auth.DemoAccess demo;

    public AdminDocumentController(DocumentService s) {
        this.s = s;
    }

    @GetMapping
    public PageResponse<DocumentDtos.View> queue(
            @CurrentUser RelodocPrincipal actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return s.scopedQueue(demo.group(actor.id()), page, size);
    }

    @PostMapping("/{id}/review")
    public DocumentDtos.View review(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @Valid @RequestBody DocumentDtos.Review w) {
        demo.document(u.id(), id);
        return s.review(u.id(), id, w);
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<InputStreamResource> content(
            @CurrentUser RelodocPrincipal u, @PathVariable UUID id) throws IOException {
        demo.document(u.id(), id);
        return DocumentController.response(s.content(u.id(), id, true), false);
    }
}
