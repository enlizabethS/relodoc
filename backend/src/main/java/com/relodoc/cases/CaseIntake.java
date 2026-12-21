package com.relodoc.cases;

import jakarta.validation.constraints.NotNull;

public record CaseIntake(
        @NotNull Location location, boolean hasHousing, boolean hasInsurance, boolean hasFunding) {
    public enum Location {
        DESTINATION,
        CONSULAR
    }

    public static final CaseIntake DEFAULT = new CaseIntake(Location.CONSULAR, false, false, false);

    public CaseIntake {
        if (location == null) throw new IllegalArgumentException("Intake location is required");
    }
}
