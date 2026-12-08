package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.RepeatPolicyType;

import java.math.BigDecimal;
import java.util.List;

public record OverallAcademicSummary(
        BigDecimal overallCgpa,
        BigDecimal totalQualityPoints,
        BigDecimal totalIncludedCredits,
        BigDecimal totalRegisteredCredits,
        BigDecimal totalFailedCredits,
        int completedSemestersCount,
        int remainingSemestersCount,
        int currentAcademicLevel,
        String currentStanding,
        String currentStandingShort,
        String graduationStatus,
        BigDecimal latestSemesterGpa,
        BigDecimal bestSemesterGpa,
        Boolean standingPromoted,
        String promotionStandingText,
        String promotionStandingDetail,
        RepeatPolicyType effectivePolicy,
        boolean policyExplicitlySelected,
        String policyWarningMessage,
        List<SemesterCalculationSummary> semesterSummaries
) {
}
