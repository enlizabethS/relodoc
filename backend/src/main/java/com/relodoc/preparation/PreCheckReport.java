package com.relodoc.preparation;

import java.time.Instant;
import java.util.List;

public record PreCheckReport(
        String engine,
        String status,
        boolean usable,
        int textCharacters,
        Instant checkedAt,
        List<Finding> findings) {
    public record Finding(String code, String severity, String ru, String en) {}

    public PreCheckReport {
        findings = List.copyOf(findings);
    }
}
