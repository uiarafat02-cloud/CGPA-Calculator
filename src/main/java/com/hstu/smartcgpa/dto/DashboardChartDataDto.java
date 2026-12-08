package com.hstu.smartcgpa.dto;

import java.math.BigDecimal;
import java.util.List;

public record DashboardChartDataDto(
        List<String> semesterLabels,
        List<BigDecimal> semesterSgpas,
        List<BigDecimal> cumulativeCgpas,
        BigDecimal completedCredits,
        BigDecimal remainingCredits,
        BigDecimal actualCgpa,
        BigDecimal targetCgpa
) {
}
