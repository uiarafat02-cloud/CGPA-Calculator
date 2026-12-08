package com.hstu.smartcgpa.model;

public enum CourseType {
    THEORETICAL("Theoretical"),
    SESSIONAL("Sessional");

    private final String label;

    CourseType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static CourseType fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return THEORETICAL;
        }
        String normalized = raw.trim().toLowerCase();
        if (normalized.contains("sessional") || normalized.contains("lab") || normalized.contains("practical")) {
            return SESSIONAL;
        }
        if (normalized.contains("theoretical") || normalized.contains("theory")) {
            return THEORETICAL;
        }
        throw new IllegalArgumentException("Unrecognized course type: " + raw);
    }
}
