package com.relodoc.template;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

public record RequirementKnowledge(
        String sourceUrl,
        LocalDate verifiedOn,
        Integer validityDays,
        Integer validityMonths,
        String validityNote,
        List<Integer> dependsOnPositions) {
    public static final RequirementKnowledge EMPTY =
            new RequirementKnowledge(null, null, null, null, "", List.of());

    public RequirementKnowledge {
        dependsOnPositions =
                dependsOnPositions == null ? List.of() : List.copyOf(dependsOnPositions);
        validityNote = validityNote == null ? "" : validityNote;
        if (validityDays != null && (validityDays < 1 || validityDays > 3650)
                || validityMonths != null && (validityMonths < 1 || validityMonths > 120)
                || validityDays != null && validityMonths != null
                || validityNote.length() > 2000
                || dependsOnPositions.size() > 100
                || dependsOnPositions.stream().anyMatch(p -> p == null || p < 1)
                || dependsOnPositions.stream().distinct().count() != dependsOnPositions.size())
            throw new IllegalArgumentException("Invalid requirement knowledge");
        if (sourceUrl != null) {
            URI u = URI.create(sourceUrl);
            if (sourceUrl.length() > 2000
                    || !"https".equals(u.getScheme())
                    || u.getHost() == null
                    || u.getUserInfo() != null)
                throw new IllegalArgumentException("Official source must use HTTPS");
        }
    }
}
