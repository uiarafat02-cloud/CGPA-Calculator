package com.hstu.smartcgpa.calculator;

import java.math.BigDecimal;
import java.util.List;

public record TargetCgpaProjection(
        BigDecimal currentCompletedCredits,
        BigDecimal currentQualityPoints,
        BigDecimal currentCgpa,
        BigDecimal remainingCredits,
        BigDecimal targetCgpa,
        BigDecimal finalTotalCredits,
        BigDecimal requiredFutureGpa,
        BigDecimal maxPossibleCgpa,
        boolean achievable,
        String explanation,
        List<FutureGpaScenario> scenarios
) {
}
