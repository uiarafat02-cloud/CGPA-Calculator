package com.hstu.smartcgpa.model;

public enum RepeatStatus {
    REGULAR("Regular"),
    REPEAT("Repeat"),
    RE_ENROLLED("Re-Enrolled");

    private final String label;

    RepeatStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static RepeatStatus fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return REGULAR;
        }
        String normalized = raw.trim().toLowerCase().replace("_", "-");
        if (normalized.equals("regular")) {
            return REGULAR;
        }
        if (normalized.equals("repeat")) {
            return REPEAT;
        }
        if (normalized.equals("re-enrolled") || normalized.equals("reenrolled") || normalized.equals("re enrolled")) {
            return RE_ENROLLED;
        }
        throw new IllegalArgumentException("Unrecognized repeat status: " + raw);
    }
}
