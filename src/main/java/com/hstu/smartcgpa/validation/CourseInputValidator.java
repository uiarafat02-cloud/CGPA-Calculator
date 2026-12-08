package com.hstu.smartcgpa.validation;

import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class CourseInputValidator {

    private static final Pattern COURSE_CODE_PATTERN = Pattern.compile("^[A-Za-z]{2,6}\\s?-?\\d{2,4}[A-Za-z]?$");

    public List<String> validateCourseFields(
            String courseCode,
            String courseName,
            BigDecimal credit,
            String rawLetterGrade,
            PublicationStatus publicationStatus,
            Map<String, GradeConfiguration> activeGradeMap
    ) {
        List<String> errors = new ArrayList<>();

        if (courseCode == null || courseCode.isBlank()) {
            errors.add("Course code is required.");
        } else if (!COURSE_CODE_PATTERN.matcher(courseCode.trim()).matches()) {
            errors.add("Course code '" + courseCode + "' does not match expected format (e.g., CSE 151).");
        }

        if (courseName == null || courseName.isBlank()) {
            errors.add("Course name is required for course " + (courseCode == null ? "" : courseCode) + ".");
        }

        if (credit == null || credit.compareTo(BigDecimal.ZERO) <= 0 || credit.compareTo(new BigDecimal("20.00")) > 0) {
            errors.add("Credit must be greater than 0 and at most 20.00.");
        }

        if (publicationStatus == PublicationStatus.PUBLISHED) {
            if (rawLetterGrade == null || rawLetterGrade.isBlank() || "-".equals(rawLetterGrade.trim())) {
                errors.add("Published course " + courseCode + " must have a valid letter grade.");
            } else if (!activeGradeMap.containsKey(rawLetterGrade.trim().toUpperCase())) {
                errors.add("Unrecognized letter grade '" + rawLetterGrade + "' for course " + courseCode + ".");
            }
        } else if (rawLetterGrade != null && !rawLetterGrade.isBlank() && !"-".equals(rawLetterGrade.trim())) {
            if (!activeGradeMap.containsKey(rawLetterGrade.trim().toUpperCase())) {
                errors.add("Unrecognized letter grade '" + rawLetterGrade + "' for course " + courseCode + ".");
            }
        }

        return errors;
    }
}
