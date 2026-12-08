package com.hstu.smartcgpa.calculator;

import java.math.BigDecimal;

public record SimulatedGradeChange(
        Long courseId,
        String letterGrade,
        BigDecimal gradePoint
) {
}
