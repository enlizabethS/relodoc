package com.relodoc.workspace;

import com.relodoc.security.*;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/cases/{id}/shares")
public class ShareController {
    private final ShareService service;

    public ShareController(ShareService s) {
        service = s;
    }

    @GetMapping
    public List<ShareDtos.Link> list(@CurrentUser RelodocPrincipal user, @PathVariable UUID id) {
        return service.list(user.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShareDtos.Created create(
            @CurrentUser RelodocPrincipal user,
            @PathVariable UUID id,
            @RequestBody @Valid ShareDtos.Create w) {
        return service.create(user.id(), id, w);
    }

    @DeleteMapping("/{shareId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
            @CurrentUser RelodocPrincipal user, @PathVariable UUID id, @PathVariable UUID shareId) {
        service.revoke(user.id(), id, shareId);
    }
}
