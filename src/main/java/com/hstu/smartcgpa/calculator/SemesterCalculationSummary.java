package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.PublicationStatus;

import java.math.BigDecimal;
import java.util.List;

public record SemesterCalculationSummary(
        Integer levelNumber,
        Integer semesterNumber,
        Integer academicYear,
        String displayLabel,
        PublicationStatus publicationStatus,
        BigDecimal sgpa,
        BigDecimal cumulativeCgpaAfterSemester,
        BigDecimal gradedCredits,
        BigDecimal registeredCredits,
        BigDecimal passedCredits,
        BigDecimal passPercentage,
        Boolean promoted,
        String promotionStatus,
        BigDecimal qualityPoints,
        int totalCourseCount,
        int publishedGradedCourseCount,
        int unpublishedCourseCount,
        int failedCourseCount,
        List<CourseEvaluationResult> courseEvaluations
) {
}
