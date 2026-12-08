package com.hstu.smartcgpa.model;

public enum PublicationStatus {
    PUBLISHED("Published"),
    UNPUBLISHED("Unpublished");

    private final String label;

    PublicationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PublicationStatus fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNPUBLISHED;
        }
        String normalized = raw.trim().toLowerCase();
        if (normalized.equals("publish") || normalized.equals("published")) {
            return PUBLISHED;
        }
        if (normalized.equals("unpublish") || normalized.equals("unpublished")) {
            return UNPUBLISHED;
        }
        throw new IllegalArgumentException("Unrecognized publication status: " + raw);
    }
}
