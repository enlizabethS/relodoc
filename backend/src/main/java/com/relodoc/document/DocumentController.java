package com.relodoc.document;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

@RestController
public class DocumentController {
    private final DocumentService s;

    public DocumentController(DocumentService s) {
        this.s = s;
    }

    @PostMapping(
            value = "/api/v1/checklist-items/{id}/documents",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.View upload(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate expiresOn,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate issuedOn)
            throws IOException {
        return s.upload(u.id(), id, file, expiresOn, issuedOn);
    }

    @GetMapping("/api/v1/checklist-items/{id}/documents")
    public PageResponse<DocumentDtos.View> history(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return s.history(u.id(), id, page, size);
    }

    @GetMapping("/api/v1/documents")
    public PageResponse<DocumentDtos.View> list(
            @CurrentUser RelodocPrincipal u,
            @RequestParam(required = false) UUID caseId,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return s.list(u.id(), caseId, status, page, size);
    }

    @GetMapping("/api/v1/documents/{id}")
    public DocumentDtos.View get(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return s.get(u.id(), id);
    }

    @PostMapping("/api/v1/documents/{id}/submit")
    public DocumentDtos.View submit(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return s.submit(u.id(), id);
    }

    @DeleteMapping("/api/v1/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        s.delete(u.id(), id);
    }

    @GetMapping("/api/v1/documents/{id}/content")
    public ResponseEntity<InputStreamResource> content(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean download)
            throws IOException {
        return response(s.content(u.id(), id, false), download);
    }

    public static ResponseEntity<InputStreamResource> response(
            DocumentDtos.Download d, boolean download) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.contentType()))
                .contentLength(d.size())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox; default-src 'none'")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                                .filename(d.name(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(d.resource());
    }
}
