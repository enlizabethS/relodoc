package com.relodoc.preparation;

import com.relodoc.checklist.*;
import com.relodoc.common.exception.*;
import com.relodoc.document.*;
import com.relodoc.security.*;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class PreparationController {
    private final PreparationService service;
    private final DocumentService documents;
    private final ChecklistItemRepository items;
    private final DocumentPreCheckService checks;

    public PreparationController(
            PreparationService s,
            DocumentService d,
            ChecklistItemRepository i,
            DocumentPreCheckService checks) {
        service = s;
        documents = d;
        items = i;
        this.checks = checks;
    }

    @GetMapping("/cases/{id}/preparation")
    public PreparationService.View view(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return service.get(u.id(), id);
    }

    @GetMapping("/dashboard/preparation")
    public List<PreparationService.View> dashboard(@CurrentUser RelodocPrincipal u) {
        return service.dashboard(u.id());
    }

    @PatchMapping("/cases/{id}/preparation/items/{itemId}")
    public PreparationService.View complete(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @PathVariable UUID itemId,
            @RequestBody @Valid ChecklistDtos.Update w) {
        return service.complete(u.id(), id, itemId, w);
    }

    @PostMapping(
            value = "/cases/{id}/preparation/items/{itemId}/documents",
            consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.View upload(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @PathVariable UUID itemId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) LocalDate expiresOn,
            @RequestParam(required = false) LocalDate issuedOn)
            throws java.io.IOException {
        items.findOwned(itemId, u.id())
                .filter(i -> i.getRelocationCase().getId().equals(id))
                .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        return documents.uploadPrepared(u.id(), itemId, file, expiresOn, issuedOn);
    }

    public record Run(boolean allowCloudAnalysis) {}

    @GetMapping("/documents/{id}/pre-check")
    public DocumentPreCheckService.View report(
            @CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return checks.get(u.id(), id);
    }

    @PostMapping("/documents/{id}/pre-check")
    public DocumentPreCheckService.View run(
            @CurrentUser RelodocPrincipal u, @PathVariable UUID id, @RequestBody Run w) {
        return checks.run(u.id(), id, w.allowCloudAnalysis());
    }
}
