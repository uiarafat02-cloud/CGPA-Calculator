package com.hstu.smartcgpa.dto;

import com.hstu.smartcgpa.calculator.TargetCgpaProjection;

import java.math.BigDecimal;

public record TargetPlannerResultDto(
        TargetCgpaProjection projection,
        BigDecimal customPlanPlannedCredits,
        BigDecimal customPlanWeightedCgpa,
        boolean customPlanAchievesTarget
) {
}
