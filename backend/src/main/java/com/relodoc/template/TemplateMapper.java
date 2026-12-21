package com.relodoc.template;

import org.springframework.stereotype.Component;

@Component
public class TemplateMapper {
    public TemplateDtos.View view(RequirementTemplate t) {
        return new TemplateDtos.View(
                t.getId(),
                t.getCountryCode(),
                t.getTitle(),
                t.getDescription(),
                t.isPublished(),
                t.getArchivedAt(),
                t.getVersion(),
                t.getItems().stream()
                        .map(
                                i ->
                                        new TemplateDtos.ItemView(
                                                i.getId(),
                                                i.getTitle(),
                                                i.getInstructions(),
                                                i.getPosition(),
                                                i.isRequired(),
                                                i.isDocumentRequired(),
                                                i.isExpiryRequired(),
                                                i.getKnowledge(),
                                                i.getStepType(),
                                                i.getPhase(),
                                                i.getStepKey(),
                                                i.getLocalization()))
                        .toList(),
                t.getLocalization());
    }
}
