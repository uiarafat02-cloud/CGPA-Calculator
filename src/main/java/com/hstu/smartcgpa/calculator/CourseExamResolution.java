package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.ExamResultStatus;
import com.hstu.smartcgpa.model.ExamType;

import java.math.BigDecimal;

public record CourseExamResolution(
        String originalLetterGrade,
        BigDecimal originalGradePoint,
        ExamType examType,
        String reExamLetterGrade,
        BigDecimal reExamGradePoint,
        String effectiveLetterGrade,
        BigDecimal effectiveGradePoint,
        ExamResultStatus resultStatus
) {
    private static final BigDecimal PASSING_MIN_GP = new BigDecimal("2.00");
    private static final BigDecimal IMPROVEMENT_MAX_EXCLUSIVE_GP = new BigDecimal("2.75");

    public static boolean isEligibleForImprovement(String originalLetterGrade, BigDecimal originalGradePoint) {
        String origLg = normalizeBlank(originalLetterGrade);
        if (origLg == null || originalGradePoint == null) {
            return false;
        }
        boolean originalIsFail = originalGradePoint.compareTo(BigDecimal.ZERO) == 0 || "F".equalsIgnoreCase(origLg);
        return !originalIsFail && originalGradePoint.compareTo(IMPROVEMENT_MAX_EXCLUSIVE_GP) < 0;
    }

    public static boolean isEligibleForRepeat(String originalLetterGrade, BigDecimal originalGradePoint) {
        String origLg = normalizeBlank(originalLetterGrade);
        if (origLg == null || originalGradePoint == null) {
            return false;
        }
        return originalGradePoint.compareTo(BigDecimal.ZERO) == 0 || "F".equalsIgnoreCase(origLg);
    }

    public static CourseExamResolution resolve(
            String originalLetterGrade,
            BigDecimal originalGradePoint,
            ExamType examType,
            String reExamLetterGrade,
            BigDecimal reExamGradePoint
    ) {
        ExamType effectiveExamType = examType != null ? examType : ExamType.REGULAR;
        String origLg = normalizeBlank(originalLetterGrade);
        String reLg = normalizeBlank(reExamLetterGrade);

        if (origLg == null || originalGradePoint == null) {
            return new CourseExamResolution(
                    null,
                    null,
                    effectiveExamType,
                    reLg,
                    reExamGradePoint,
                    null,
                    null,
                    ExamResultStatus.PENDING
            );
        }

        boolean originalIsFail = originalGradePoint.compareTo(BigDecimal.ZERO) == 0 || "F".equalsIgnoreCase(origLg);

        if (effectiveExamType == ExamType.IMPROVEMENT && reLg != null && reExamGradePoint != null) {
            if (originalIsFail) {
                // Failed (F) courses require Repeat Examination rather than Improvement
                return new CourseExamResolution(
                        origLg, originalGradePoint, ExamType.IMPROVEMENT,
                        reLg, reExamGradePoint,
                        "F", BigDecimal.ZERO.setScale(2), ExamResultStatus.FAILED
                );
            }
            if (originalGradePoint.compareTo(IMPROVEMENT_MAX_EXCLUSIVE_GP) >= 0) {
                // Courses with 2.75 or above are not eligible for Improvement -> retain original grade
                return new CourseExamResolution(
                        origLg, originalGradePoint, ExamType.IMPROVEMENT,
                        reLg, reExamGradePoint,
                        origLg, originalGradePoint, ExamResultStatus.ORIGINAL_RETAINED
                );
            }
            boolean reIsBetter = reExamGradePoint.compareTo(originalGradePoint) > 0;
            if (reIsBetter) {
                return new CourseExamResolution(
                        origLg, originalGradePoint, ExamType.IMPROVEMENT,
                        reLg, reExamGradePoint,
                        reLg, reExamGradePoint, ExamResultStatus.IMPROVED
                );
            }
            // Improvement grade is lower, equal, or F when original was passing (< 2.75) -> retain original grade
            return new CourseExamResolution(
                    origLg, originalGradePoint, ExamType.IMPROVEMENT,
                    reLg, reExamGradePoint,
                    origLg, originalGradePoint, ExamResultStatus.ORIGINAL_RETAINED
            );
        }

        if (effectiveExamType == ExamType.REPEAT && reLg != null && reExamGradePoint != null) {
            if (!originalIsFail) {
                // Repeat only applies to F courses; fallback safely to retaining passing original grade
                return new CourseExamResolution(
                        origLg, originalGradePoint, ExamType.REPEAT,
                        reLg, reExamGradePoint,
                        origLg, originalGradePoint, ExamResultStatus.ORIGINAL_RETAINED
                );
            }
            boolean repeatPassed = reExamGradePoint.compareTo(PASSING_MIN_GP) >= 0
                    || (reExamGradePoint.compareTo(BigDecimal.ZERO) > 0 && !"F".equalsIgnoreCase(reLg));
            if (repeatPassed) {
                return new CourseExamResolution(
                        origLg, originalGradePoint, ExamType.REPEAT,
                        reLg, reExamGradePoint,
                        reLg, reExamGradePoint, ExamResultStatus.PASSED
                );
            }
            return new CourseExamResolution(
                    origLg, originalGradePoint, ExamType.REPEAT,
                    reLg, reExamGradePoint,
                    "F", BigDecimal.ZERO.setScale(2), ExamResultStatus.FAILED
            );
        }

        // Regular exam or missing re-exam result -> use original grade
        if (originalIsFail) {
            return new CourseExamResolution(
                    origLg, originalGradePoint, effectiveExamType,
                    reLg, reExamGradePoint,
                    origLg, originalGradePoint, ExamResultStatus.FAILED
            );
        }
        return new CourseExamResolution(
                origLg, originalGradePoint, effectiveExamType,
                reLg, reExamGradePoint,
                origLg, originalGradePoint, ExamResultStatus.PASSED
        );
    }

    private static String normalizeBlank(String s) {
        if (s == null) {
            return null;
        }
        String trimmed = s.trim();
        return (trimmed.isEmpty() || "-".equals(trimmed)) ? null : trimmed.toUpperCase();
    }
}
