package com.relodoc.workspace;

import com.relodoc.security.*;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CaseWorkspaceController {
    private final CaseWorkspaceService service;

    public CaseWorkspaceController(CaseWorkspaceService service) {
        this.service = service;
    }

    @GetMapping("/cases/{id}/workspace")
    public WorkspaceDtos.View get(@CurrentUser RelodocPrincipal user, @PathVariable UUID id) {
        return service.get(user.id(), id);
    }

    @PatchMapping("/cases/{id}/travel-dates")
    public WorkspaceDtos.View dates(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceDtos.Dates w) {
        return service.dates(user.id(), id, w);
    }

    @PostMapping("/cases/{id}/members")
    public WorkspaceDtos.View add(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceDtos.MemberCreate w) {
        return service.add(user.id(), id, w);
    }

    @DeleteMapping("/cases/{id}/members/{memberId}")
    public WorkspaceDtos.View remove(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @PathVariable UUID memberId) {
        return service.remove(user.id(), id, memberId);
    }

    @PatchMapping("/checklist-items/{id}/legalization")
    public WorkspaceDtos.Legalization mark(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceDtos.LegalizationUpdate w) {
        return service.mark(user.id(), id, w);
    }
}
