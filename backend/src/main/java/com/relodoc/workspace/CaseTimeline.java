package com.relodoc.workspace;

import com.relodoc.cases.*;

import java.time.*;
import java.util.*;

public final class CaseTimeline {
    private CaseTimeline() {}

    public record Event(String kind, LocalDate date, UUID itemId, String titleRu, String titleEn) {}

    public record View(
            LocalDate today,
            List<Event> events,
            String registrationSource,
            boolean moveInAssumed) {}

    public static View create(RelocationCase c, LocalDate today) {
        List<Event> events = new ArrayList<>();
        events.add(new Event("TODAY", today, null, "Сегодня", "Today"));
        for (var item : c.getItems()) {
            var freshness =
                    Freshness.calculate(
                            item.getKnowledge(), c.getPlannedSubmissionOn(), null, today);
            if (freshness.earliestSafeIssueDate() != null)
                events.add(
                        new Event(
                                "SAFE_ISSUE",
                                freshness.earliestSafeIssueDate(),
                                item.getId(),
                                item.getLocalization().ru().title(),
                                item.getLocalization().en().title()));
        }
        if (c.getPlannedSubmissionOn() != null)
            events.add(
                    new Event(
                            "SUBMISSION",
                            c.getPlannedSubmissionOn(),
                            null,
                            "Подача документов",
                            "Authority submission"));
        if (c.getPlannedArrivalDate() != null)
            events.add(
                    new Event(
                            "ARRIVAL",
                            c.getPlannedArrivalDate(),
                            null,
                            "Приезд / въезд",
                            "Arrival / entry"));
        LocalDate move =
                c.getPlannedMoveInDate() != null
                        ? c.getPlannedMoveInDate()
                        : c.getPlannedArrivalDate();
        String source = null;
        if (move != null && Set.of("AT", "DE").contains(c.getCountryCode())) {
            events.add(
                    new Event(
                            "MOVE_IN", move, null, "Заселение в жильё", "Move into accommodation"));
            boolean at = c.getCountryCode().equals("AT");
            events.add(
                    new Event(
                            "REGISTRATION",
                            move.plusDays(at ? 3 : 14),
                            null,
                            at
                                    ? "Meldezettel: три календарных дня после заселения"
                                    : "Anmeldung: две недели после заселения",
                            at
                                    ? "Meldezettel: three calendar days after moving in"
                                    : "Anmeldung: two weeks after moving in"));
            source =
                    at
                            ? "https://www.oesterreich.gv.at/de/themen/persoenliche_dokumente_und_bestaetigungen/an__abmeldung_des_wohnsitzes/Seite.1180200"
                            : "https://www.gesetze-im-internet.de/bmg/__17.html";
        }
        events.sort(Comparator.comparing(Event::date).thenComparing(Event::kind));
        return new View(
                today,
                List.copyOf(events),
                source,
                c.getPlannedMoveInDate() == null && c.getPlannedArrivalDate() != null);
    }
}
