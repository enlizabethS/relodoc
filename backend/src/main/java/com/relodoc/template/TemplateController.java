package com.relodoc.template;

import com.relodoc.common.dto.PageResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/templates")
public class TemplateController {
    private final TemplateService service;

    public TemplateController(TemplateService s) {
        service = s;
    }

    @GetMapping
    public PageResponse<TemplateDtos.View> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(false, page, size);
    }

    @GetMapping("/{id}")
    public TemplateDtos.View get(@PathVariable UUID id) {
        return service.get(id, false);
    }
}
