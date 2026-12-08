package com.hstu.smartcgpa.calculator;

import java.math.BigDecimal;

public record FutureGpaScenario(
        BigDecimal assumedFutureGpa,
        BigDecimal projectedFinalCgpa,
        boolean meetsTarget
) {
}
