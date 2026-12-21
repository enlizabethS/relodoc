package com.relodoc.workspace;

import com.relodoc.cases.RelocationCase;
import com.relodoc.checklist.ChecklistItem;
import com.relodoc.template.*;

import java.util.*;

public final class FamilySteps {
    private FamilySteps() {}

    public static List<ChecklistItem> generate(RelocationCase c, CaseMember member) {
        int next = c.getItems().stream().mapToInt(ChecklistItem::getPosition).max().orElse(0) + 1;
        var passport =
                step(
                        c,
                        member,
                        "FAMILY_PASSPORT",
                        next,
                        1,
                        "Паспорт участника",
                        "Member passport",
                        "Проверьте паспорт и приложите читаемую копию. Срок действия зависит от"
                                + " маршрута.",
                        "Check the passport and attach a readable copy. Validity requirements"
                                + " depend on the route.",
                        true,
                        List.of());
        var relation =
                step(
                        c,
                        member,
                        member.getRole() == CaseMember.Role.CHILD
                                ? "CHILD_BIRTH"
                                : "FAMILY_MARRIAGE",
                        next + 1,
                        2,
                        member.getRole() == CaseMember.Role.CHILD
                                ? "Свидетельство о рождении ребёнка"
                                : "Свидетельство о браке / партнёрстве",
                        member.getRole() == CaseMember.Role.CHILD
                                ? "Child birth certificate"
                                : "Marriage / partnership certificate",
                        "Подтвердите родство. Проверьте применимость апостиля, легализации и"
                            + " перевода с учётом страны выдачи; наличие родства само по себе не"
                            + " даёт права на семейный ВНЖ.",
                        "Evidence the relationship. Confirm apostille, legalisation and translation"
                                + " based on the issuing country; the relationship alone does not"
                                + " establish family residence eligibility.",
                        false,
                        List.of(next));
        var insurance =
                step(
                        c,
                        member,
                        "FAMILY_INSURANCE",
                        next + 2,
                        2,
                        "Медицинская страховка участника",
                        "Member health insurance",
                        "Оформите отдельное покрытие или включение в семейный полис, принимаемый"
                                + " ведомством. Проверьте даты и покрытие.",
                        "Arrange individual cover or inclusion in a family policy accepted by the"
                                + " authority. Check dates and coverage.",
                        true,
                        List.of(next));
        return List.of(passport, relation, insurance);
    }

    private static ChecklistItem step(
            RelocationCase c,
            CaseMember m,
            String key,
            int pos,
            int phase,
            String ru,
            String en,
            String bodyRu,
            String bodyEn,
            boolean expiry,
            List<Integer> dependencies) {
        String source =
                switch (c.getCountryCode()) {
                    case "AT" ->
                            "https://oead.at/en/to-austria/entry-and-residence/residence-permit-student-no-mobility-programme/";
                    case "DE" ->
                            "https://www.make-it-in-germany.com/en/visa-recognition/family-reunification";
                    case "ES" ->
                            "https://www.inclusion.gob.es/web/unidadgrandesempresas/teletrabajadores";
                    case "PT" ->
                            "https://aima.gov.pt/pt/viver/reagrupamento-familiar-com-familiar-fora-de-territorio-nacional-art-98-o-n-o-1";
                    default ->
                            "https://u.ae/en/information-and-services/visa-and-emirates-id/residence-visas/residence-visa-for-family-members";
                };
        var content =
                new LocalizedContent(
                        new LocalizedContent.Text(
                                ru,
                                bodyRu,
                                "Уточните применимость семейного маршрута у ведомства."),
                        new LocalizedContent.Text(
                                en,
                                bodyEn,
                                "Confirm family-route eligibility with the authority."));
        return ChecklistItem.familyDocument(
                c,
                m,
                key,
                pos,
                phase,
                content,
                new RequirementKnowledge(
                        source, java.time.LocalDate.of(2026, 12, 18), null, null, "", dependencies),
                expiry);
    }
}
