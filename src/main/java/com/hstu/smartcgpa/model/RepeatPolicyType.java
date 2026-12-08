package com.hstu.smartcgpa.model;

public enum RepeatPolicyType {
    COUNT_ALL_ATTEMPTS("Count all attempts"),
    REPLACE_WITH_LATEST("Replace previous attempt with latest attempt"),
    KEEP_BEST_GRADE("Keep best grade"),
    MANUAL_SELECTION("Manually select the attempt");

    private final String label;

    RepeatPolicyType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
