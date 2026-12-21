package com.relodoc.cases;

import com.relodoc.checklist.ChecklistItem;
import com.relodoc.template.*;

import java.util.*;

/** Deterministic phase-aware DAG planner. User claims never approve document copies. */
public final class CasePlanner {
    private record Node(
            String key,
            TemplateItem source,
            int phase,
            Set<String> dependencies,
            LocalizedContent content,
            RequirementKnowledge knowledge,
            boolean completed) {}

    public List<ChecklistItem> plan(
            RelocationCase c, RequirementTemplate template, CaseIntake intake) {
        Objects.requireNonNull(intake);
        Map<Integer, String> sourceKeys = new HashMap<>();
        for (var item : template.getItems())
            sourceKeys.put(
                    item.getPosition(),
                    item.getStepKey() == null ? "CUSTOM_" + item.getPosition() : item.getStepKey());
        List<Node> nodes = new ArrayList<>();
        boolean local = intake.location() == CaseIntake.Location.DESTINATION;
        for (var item : template.getItems()) {
            String key = sourceKeys.get(item.getPosition());
            int phase = item.getPhase();
            if (local && key.equals("REGISTRATION")) phase = 1;
            Set<String> deps = new LinkedHashSet<>();
            if (!(local && key.equals("REGISTRATION")))
                for (int position : item.getKnowledge().dependsOnPositions()) {
                    String dependency = sourceKeys.get(position);
                    if (dependency == null)
                        throw new IllegalArgumentException("Dependency is missing");
                    deps.add(dependency);
                }
            String acquisition =
                    switch (key) {
                        case "HOUSING" -> "PREPARE_HOUSING";
                        case "INSURANCE" -> "PREPARE_INSURANCE";
                        case "FUNDING", "EMPLOYMENT" -> "PREPARE_FUNDING";
                        case "BANK" -> "OPEN_BANK_ACCOUNT";
                        default -> null;
                    };
            if (acquisition != null) {
                if (nodes.stream().noneMatch(n -> n.key().equals(acquisition))) {
                    boolean ready =
                            switch (acquisition) {
                                case "PREPARE_HOUSING" -> intake.hasHousing();
                                case "PREPARE_INSURANCE" -> intake.hasInsurance();
                                case "OPEN_BANK_ACCOUNT" -> false;
                                default -> intake.hasFunding();
                            };
                    String ru =
                            switch (acquisition) {
                                case "PREPARE_HOUSING" -> "Организовать жильё";
                                case "PREPARE_INSURANCE" -> "Организовать страховку";
                                case "OPEN_BANK_ACCOUNT" -> "Открыть подходящий банковский счёт";
                                default -> "Подготовить доход / спонсорство";
                            };
                    String en =
                            switch (acquisition) {
                                case "PREPARE_HOUSING" -> "Arrange accommodation";
                                case "PREPARE_INSURANCE" -> "Arrange insurance";
                                case "OPEN_BANK_ACCOUNT" -> "Open a suitable bank account";
                                default -> "Arrange income / sponsorship";
                            };
                    nodes.add(
                            action(
                                    acquisition,
                                    1,
                                    acquisition.equals("OPEN_BANK_ACCOUNT")
                                                    && sourceKeys.containsValue("NIF")
                                            ? Set.of("NIF")
                                            : Set.of(),
                                    ru,
                                    en,
                                    ready
                                            ? "Вы указали, что основание уже есть. Действие"
                                                    + " выполнено; загрузите подтверждение на"
                                                    + " соответствующем шаге. Эксперт проверит его"
                                                    + " отдельно."
                                            : "Получите подходящее подтверждение по официальной"
                                                    + " инструкции ниже. После этого отметьте"
                                                    + " действие и загрузите доказательство на"
                                                    + " следующем шаге.",
                                    ready
                                            ? "You already have this basis. The preparation action"
                                                    + " is complete; upload evidence at the related"
                                                    + " step for separate expert review."
                                            : "Arrange suitable evidence using the official"
                                                    + " instructions below. Then mark this action"
                                                    + " done and upload the evidence at the related"
                                                    + " step.",
                                    item.getKnowledge(),
                                    ready));
                }
                deps.add(acquisition);
            }
            nodes.add(
                    new Node(
                            key,
                            item,
                            phase,
                            deps,
                            item.getLocalization(),
                            item.getKnowledge(),
                            false));
        }
        if (nodes.stream().noneMatch(n -> n.key().equals("PREPARE_HOUSING"))) {
            nodes.add(
                    action(
                            "ACCOMMODATION_PLAN",
                            1,
                            Set.of(),
                            "Спланировать жильё после переезда",
                            "Plan accommodation after relocation",
                            "Это необязательная задача планирования, не универсальное визовое"
                                + " требование. Если жильё уже есть, действие выполнено. Иначе"
                                + " определите допустимый вариант проживания и бюджет; документы"
                                + " загружайте только там, где их требует маршрут.",
                            "This is an optional planning action, not a universal visa requirement."
                                + " If accommodation is arranged, this action is complete."
                                + " Otherwise plan suitable accommodation and costs; upload"
                                + " evidence only where your route requires it.",
                            firstKnowledge(template),
                            intake.hasHousing()));
        }
        if (local) {
            nodes.add(
                    action(
                            "LOCAL_ELIGIBILITY",
                            1,
                            Set.of(),
                            "Подтвердить право местной подачи",
                            "Confirm eligibility for an in-country application",
                            "Сверьте с компетентным ведомством ваше законное пребывание и право"
                                + " подать внутри страны. Само присутствие в стране этого права не"
                                + " даёт. Если местная подача недоступна, создайте консульский"
                                + " маршрут.",
                            "Confirm lawful stay and eligibility to apply locally with the"
                                + " competent authority. Physical presence alone does not establish"
                                + " eligibility. If local filing is unavailable, create a consular"
                                + " route.",
                            firstKnowledge(template),
                            false));
        } else {
            nodes.add(
                    action(
                            "CONSULAR_APPOINTMENT",
                            3,
                            Set.of(),
                            template.getCountryCode().equals("AE")
                                    ? "Проверить канал GDRFA / Amer"
                                    : "Записаться в компетентное консульство",
                            template.getCountryCode().equals("AE")
                                    ? "Confirm the GDRFA / Amer channel"
                                    : "Book the competent consular appointment",
                            "Определите представительство по месту законного проживания, проверьте"
                                    + " его текущий перечень и получите запись. Для ОАЭ используйте"
                                    + " указанный GDRFA / Amer канал, если консульская виза не"
                                    + " предусмотрена.",
                            "Identify the representation serving your lawful residence, check its"
                                + " current checklist and book an appointment. For the UAE, use the"
                                + " specified GDRFA / Amer channel when no consular visa procedure"
                                + " applies.",
                            firstKnowledge(template),
                            false));
            if (Set.of("AT", "DE", "ES", "PT").contains(template.getCountryCode()))
                nodes.add(
                        action(
                                "ENTRY_VISA",
                                4,
                                Set.of(),
                                "Получить национальную визу D, если требуется",
                                "Obtain a national D visa where required",
                                "После положительного решения выполните указания представительства"
                                    + " о национальной визе и сроках въезда. Для австрийского"
                                    + " студенческого ВНЖ виза D для получения карточки оформляется"
                                    + " после одобрения. Не покупайте поездку, считая запись"
                                    + " одобрением.",
                                "After approval, follow the representation's instructions on the"
                                        + " national visa and entry window. For an Austrian student"
                                        + " permit, the D visa for collecting the card follows"
                                        + " approval. An appointment is not a visa approval.",
                                firstKnowledge(template),
                                false));
        }
        if (template.getCountryCode().equals("AT"))
            nodes.add(
                    action(
                            "RESIDENCE_CARD",
                            4,
                            Set.of("REGISTRATION"),
                            "Завершить зачисление и получить карточку ВНЖ",
                            "Complete enrolment and collect the residence card",
                            "Завершите требуемое личное зачисление JKU и подготовьте регистрацию,"
                                + " страховку и оригиналы для получения разрешения. Следуйте"
                                + " условиям уведомления ведомства и сроку законного пребывания.",
                            "Complete the required personal JKU enrolment and prepare address"
                                + " registration, insurance and originals for permit collection."
                                + " Follow the authority's notice and the lawful-stay deadline.",
                            firstKnowledge(template),
                            false));
        // Submission follows evidence; post-arrival work follows submission and entry permission.
        for (var node : nodes) {
            if (node.phase() == 3) {
                for (var prior : nodes)
                    if (prior.phase() < 3 && !prior.key().equals("ACCOMMODATION_PLAN"))
                        node.dependencies().add(prior.key());
                if (!local && !node.key().equals("CONSULAR_APPOINTMENT"))
                    node.dependencies().add("CONSULAR_APPOINTMENT");
            }
            if (node.phase() == 4) {
                for (var prior : nodes)
                    if (prior.phase() == 3) node.dependencies().add(prior.key());
                if (!node.key().equals("ENTRY_VISA")
                        && nodes.stream().anyMatch(n -> n.key().equals("ENTRY_VISA")))
                    node.dependencies().add("ENTRY_VISA");
            }
            if (local && node.phase() > 1) node.dependencies().add("LOCAL_ELIGIBILITY");
        }
        List<Node> ordered = new ArrayList<>();
        Set<String> emitted = new HashSet<>();
        while (ordered.size() < nodes.size()) {
            Node next =
                    nodes.stream()
                            .filter(
                                    n ->
                                            !emitted.contains(n.key())
                                                    && emitted.containsAll(n.dependencies()))
                            .min(
                                    Comparator.comparingInt(Node::phase)
                                            .thenComparingInt(nodes::indexOf))
                            .orElseThrow(
                                    () ->
                                            new IllegalArgumentException(
                                                    "Checklist dependencies contain a cycle"));
            ordered.add(next);
            emitted.add(next.key());
        }
        Map<String, Integer> positions = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) positions.put(ordered.get(i).key(), i + 1);
        List<ChecklistItem> result = new ArrayList<>();
        for (var node : ordered) {
            var k = node.knowledge();
            var knowledge =
                    new RequirementKnowledge(
                            k.sourceUrl(),
                            k.verifiedOn(),
                            k.validityDays(),
                            k.validityMonths(),
                            k.validityNote(),
                            node.dependencies().stream().map(positions::get).sorted().toList());
            int position = positions.get(node.key());
            result.add(
                    node.source() == null
                            ? ChecklistItem.action(
                                    c,
                                    node.key(),
                                    position,
                                    node.phase(),
                                    node.content(),
                                    knowledge,
                                    node.completed())
                            : new ChecklistItem(
                                    c, node.source(), position, node.phase(), knowledge));
        }
        result.stream()
                .filter(i -> "ACCOMMODATION_PLAN".equals(i.getStepKey()))
                .forEach(ChecklistItem::makeOptionalPlanning);
        return result;
    }

    private RequirementKnowledge firstKnowledge(RequirementTemplate t) {
        return t.getItems().stream()
                .map(TemplateItem::getKnowledge)
                .filter(k -> k.sourceUrl() != null)
                .findFirst()
                .orElse(RequirementKnowledge.EMPTY);
    }

    private Node action(
            String key,
            int phase,
            Set<String> deps,
            String ru,
            String en,
            String ruBody,
            String enBody,
            RequirementKnowledge knowledge,
            boolean completed) {
        return new Node(
                key,
                null,
                phase,
                new LinkedHashSet<>(deps),
                new LocalizedContent(
                        new LocalizedContent.Text(ru, ruBody, ""),
                        new LocalizedContent.Text(en, enBody, "")),
                knowledge,
                completed);
    }
}
