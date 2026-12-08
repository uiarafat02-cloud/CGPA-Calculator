package com.hstu.smartcgpa.calculator;

public record ExamAttemptRecord(
        String examType,
        String originalGrade,
        String newGrade,
        String effectiveGrade,
        String status,
        String recordedAt
) {
}
