package com.relodoc.template;

import com.relodoc.common.dto.PageResponse;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/templates")
public class AdminTemplateController {
    private final TemplateService service;

    public AdminTemplateController(TemplateService s) {
        service = s;
    }

    @GetMapping
    public PageResponse<TemplateDtos.View> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(true, page, size);
    }

    @GetMapping("/{id}")
    public TemplateDtos.View get(@PathVariable UUID id) {
        return service.get(id, true);
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public TemplateDtos.View create(
            @CurrentUser RelodocPrincipal u, @Valid @RequestBody TemplateDtos.Write w) {
        return service.save(u.id(), null, w);
    }

    @PutMapping("/{id}")
    public TemplateDtos.View update(
            @CurrentUser RelodocPrincipal u,
            @PathVariable UUID id,
            @Valid @RequestBody TemplateDtos.Write w) {
        return service.save(u.id(), id, w);
    }
}
