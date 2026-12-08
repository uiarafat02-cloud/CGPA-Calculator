package com.hstu.smartcgpa.model;

public enum ExamType {
    REGULAR("Regular"),
    IMPROVEMENT("Improvement"),
    REPEAT("Repeat");

    private final String label;

    ExamType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ExamType fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return REGULAR;
        }
        String normalized = raw.trim().toUpperCase();
        return switch (normalized) {
            case "IMPROVEMENT", "IMP" -> IMPROVEMENT;
            case "REPEAT", "RETAKE" -> REPEAT;
            default -> REGULAR;
        };
    }
}
