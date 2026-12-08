package com.hstu.smartcgpa.dto;

import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.calculator.SemesterCalculationSummary;

import java.math.BigDecimal;
import java.util.Map;

public record SimulationResultDto(
        OverallAcademicSummary actualSummary,
        OverallAcademicSummary simulatedSummary,
        BigDecimal cgpaDelta,
        int modifiedCourseCount,
        Map<Long, String> selectedGradesByCourseId,
        boolean meetsTargetAfterSimulation,
        BigDecimal targetCgpa,
        Map<String, SemesterCalculationSummary> actualSemesterMap,
        Map<String, SemesterCalculationSummary> simulatedSemesterMap
) {
}
