package com.relodoc.checklist;

import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/checklist-items")
public class ChecklistController {
    private final ChecklistService s;

    public ChecklistController(ChecklistService s) {
        this.s = s;
    }

    @PatchMapping("/{id}")
    public ChecklistDtos.View update(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @Valid @RequestBody ChecklistDtos.Update w) {
        return s.update(u.id(), id, w);
    }
}
