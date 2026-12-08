package com.hstu.smartcgpa.model;

public enum ExamResultStatus {
    IMPROVED("Improved", "success"),
    PASSED("Passed", "success"),
    ORIGINAL_RETAINED("Original Grade Retained", "primary"),
    FAILED("Failed", "danger"),
    PENDING("Pending", "secondary");

    private final String label;
    private final String badgeTone;

    ExamResultStatus(String label, String badgeTone) {
        this.label = label;
        this.badgeTone = badgeTone;
    }

    public String getLabel() {
        return label;
    }

    public String getBadgeTone() {
        return badgeTone;
    }
}
