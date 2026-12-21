package com.relodoc.cases;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cases")
public class RelocationCaseController {
    private final RelocationCaseService s;

    public RelocationCaseController(RelocationCaseService s) {
        this.s = s;
    }

    @GetMapping
    public PageResponse<CaseDtos.View> list(
            @CurrentUser RelodocPrincipal u,
            @RequestParam(defaultValue = "ACTIVE") CaseStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return s.list(u.id(), status, page, size);
    }

    @GetMapping("/{id}")
    public CaseDtos.View get(@CurrentUser RelodocPrincipal u, @PathVariable UUID id) {
        return s.get(u.id(), id);
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public CaseDtos.View create(
            @CurrentUser RelodocPrincipal u, @Valid @RequestBody CaseDtos.Create w) {
        return s.create(u.id(), w);
    }

    @PatchMapping("/{id}")
    public CaseDtos.View update(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @Valid @RequestBody CaseDtos.Update w) {
        return s.update(u.id(), id, w);
    }
}
