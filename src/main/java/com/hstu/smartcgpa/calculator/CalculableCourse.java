package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.ExamResultStatus;
import com.hstu.smartcgpa.model.ExamType;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatStatus;

import java.math.BigDecimal;

public record CalculableCourse(
        Long courseId,
        String courseCode,
        String courseName,
        BigDecimal credit,
        Integer levelNumber,
        Integer semesterNumber,
        Integer academicYear,
        RepeatStatus repeatStatus,
        String letterGrade,
        BigDecimal gradePoint,
        PublicationStatus publicationStatus,
        boolean manuallyIncludedInCgpa,
        String originalLetterGrade,
        BigDecimal originalGradePoint,
        ExamType examType,
        String reExamLetterGrade,
        BigDecimal reExamGradePoint
) {
    public CalculableCourse(
            Long courseId,
            String courseCode,
            String courseName,
            BigDecimal credit,
            Integer levelNumber,
            Integer semesterNumber,
            Integer academicYear,
            RepeatStatus repeatStatus,
            String letterGrade,
            BigDecimal gradePoint,
            PublicationStatus publicationStatus,
            boolean manuallyIncludedInCgpa
    ) {
        this(
                courseId,
                courseCode,
                courseName,
                credit,
                levelNumber,
                semesterNumber,
                academicYear,
                repeatStatus,
                letterGrade,
                gradePoint,
                publicationStatus,
                manuallyIncludedInCgpa,
                letterGrade,
                gradePoint,
                ExamType.REGULAR,
                null,
                null
        );
    }

    public String normalizedCourseCode() {
        if (courseCode == null) {
            return "";
        }
        return courseCode.trim().toUpperCase().replaceAll("\\s+", " ");
    }

    public CourseExamResolution resolveExam() {
        String origLg = (originalLetterGrade != null && !originalLetterGrade.isBlank()) ? originalLetterGrade : letterGrade;
        BigDecimal origGp = originalGradePoint != null ? originalGradePoint : gradePoint;
        return CourseExamResolution.resolve(origLg, origGp, examType, reExamLetterGrade, reExamGradePoint);
    }

    public String effectiveLetterGrade() {
        return resolveExam().effectiveLetterGrade();
    }

    public BigDecimal effectiveGradePoint() {
        return resolveExam().effectiveGradePoint();
    }

    public ExamResultStatus examResultStatus() {
        return resolveExam().resultStatus();
    }

    public boolean isPublishedAndGraded() {
        CourseExamResolution res = resolveExam();
        return publicationStatus == PublicationStatus.PUBLISHED
                && res.effectiveLetterGrade() != null
                && !res.effectiveLetterGrade().isBlank()
                && res.effectiveGradePoint() != null;
    }

    public CalculableCourse withSimulatedGrade(String newLetterGrade, BigDecimal newGradePoint) {
        PublicationStatus newPub = (newLetterGrade == null || newLetterGrade.isBlank() || newGradePoint == null)
                ? PublicationStatus.UNPUBLISHED
                : PublicationStatus.PUBLISHED;
        return new CalculableCourse(
                courseId,
                courseCode,
                courseName,
                credit,
                levelNumber,
                semesterNumber,
                academicYear,
                repeatStatus,
                newLetterGrade,
                newGradePoint,
                newPub,
                manuallyIncludedInCgpa,
                newLetterGrade,
                newGradePoint,
                ExamType.REGULAR,
                null,
                null
        );
    }
}
