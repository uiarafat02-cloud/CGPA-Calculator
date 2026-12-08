package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.ExamResultStatus;
import com.hstu.smartcgpa.model.ExamType;

import java.math.BigDecimal;

public record CourseEvaluationResult(
        CalculableCourse course,
        boolean includedInCgpa,
        String inclusionReason,
        BigDecimal qualityPoints,
        String originalLetterGrade,
        String reExamLetterGrade,
        String effectiveLetterGrade,
        BigDecimal effectiveGradePoint,
        ExamType examType,
        ExamResultStatus resultStatus
) {
    public CourseEvaluationResult(
            CalculableCourse course,
            boolean includedInCgpa,
            String inclusionReason,
            BigDecimal qualityPoints
    ) {
        this(
                course,
                includedInCgpa,
                inclusionReason,
                qualityPoints,
                course != null ? course.resolveExam().originalLetterGrade() : null,
                course != null ? course.resolveExam().reExamLetterGrade() : null,
                course != null ? course.resolveExam().effectiveLetterGrade() : null,
                course != null ? course.resolveExam().effectiveGradePoint() : null,
                course != null && course.examType() != null ? course.examType() : ExamType.REGULAR,
                course != null ? course.resolveExam().resultStatus() : ExamResultStatus.PENDING
        );
    }
}
