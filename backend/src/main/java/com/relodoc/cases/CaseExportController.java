package com.relodoc.cases;

import com.relodoc.document.DocumentController;
import com.relodoc.security.*;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cases/{id}/export")
public class CaseExportController {
    private final CaseExportService service;

    public CaseExportController(CaseExportService service) {
        this.service = service;
    }

    @GetMapping("/inventory.pdf")
    public ResponseEntity<InputStreamResource> inventory(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "ru") String lang)
            throws IOException {
        return DocumentController.response(service.inventory(user.id(), id, lang), true);
    }

    @GetMapping("/documents.zip")
    public ResponseEntity<InputStreamResource> archive(
            @CurrentUser RelodocPrincipal user, @PathVariable UUID id) throws IOException {
        return DocumentController.response(service.archive(user.id(), id), true);
    }

    @GetMapping("/prepared-inventory.pdf")
    public ResponseEntity<InputStreamResource> preparedInventory(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "ru") String lang)
            throws IOException {
        return DocumentController.response(service.inventoryPrepared(user.id(), id, lang), true);
    }

    @GetMapping("/prepared-documents.zip")
    public ResponseEntity<InputStreamResource> preparedArchive(
            @CurrentUser RelodocPrincipal user, @PathVariable UUID id) throws IOException {
        return DocumentController.response(service.archivePrepared(user.id(), id), true);
    }
}
