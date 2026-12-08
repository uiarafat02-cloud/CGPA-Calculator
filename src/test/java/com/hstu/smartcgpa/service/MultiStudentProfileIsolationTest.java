package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MultiStudentProfileIsolationTest {

    @Autowired
    private ProfileService profileService;

    @Autowired
    private SemesterService semesterService;

    @Autowired
    private AcademicCalculationService calculationService;

    @Test
    void keepsEachStudentsSemestersAndCgpaIsolatedAndDynamic() {
        StudentProfile studentA = profileService.createProfile(
                "Student A", "2402001", "CSE", "CSE", "2023-2024",
                new BigDecimal("160.00"), new BigDecimal("3.75")
        );
        Semester semA = semesterService.createSemester(1, 1, 2024, "B.Sc. in CSE", PublicationStatus.PUBLISHED);
        Course courseA = semesterService.addCourseToSemester(
                semA.getId(), "CSE 101", "Fundamentals", new BigDecimal("3.00"),
                CourseType.THEORETICAL, RepeatStatus.REGULAR, PublicationStatus.PUBLISHED, "A+"
        );
        assertThat(calculationService.calculateForActiveProfile().overallCgpa()).isEqualByComparingTo("4.00");

        // Switch to Student B — Student B starts with empty records
        StudentProfile studentB = profileService.createProfile(
                "Student B", "2403002", "EEE", "ECE", "2024-2025",
                new BigDecimal("160.00"), new BigDecimal("3.50")
        );
        assertThat(semesterService.getSemestersForActiveProfile()).isEmpty();
        assertThat(calculationService.calculateForActiveProfile().overallCgpa()).isEqualByComparingTo("0.00");

        Semester semB = semesterService.createSemester(1, 1, 2024, "B.Sc. in EEE", PublicationStatus.PUBLISHED);
        semesterService.addCourseToSemester(
                semB.getId(), "EEE 101", "Circuits", new BigDecimal("3.00"),
                CourseType.THEORETICAL, RepeatStatus.REGULAR, PublicationStatus.PUBLISHED, "B"
        );
        assertThat(calculationService.calculateForActiveProfile().overallCgpa()).isEqualByComparingTo("3.00");

        // Switch back to Student A and edit courseA -> B+ (3.25)
        profileService.switchActiveProfile(studentA.getId());
        assertThat(semesterService.getSemestersForActiveProfile()).hasSize(1);
        semesterService.updateCourse(
                semA.getId(), courseA.getId(), "CSE 101", "Fundamentals", new BigDecimal("3.00"),
                CourseType.THEORETICAL, RepeatStatus.REGULAR, PublicationStatus.PUBLISHED, "B+"
        );
        OverallAcademicSummary updatedA = calculationService.calculateForActiveProfile();
        assertThat(updatedA.overallCgpa()).isEqualByComparingTo("3.25");

        // Policy switch on Student A stays isolated from Student B
        profileService.updateRepeatPolicy(studentA.getId(), RepeatPolicyType.KEEP_BEST_GRADE);
        profileService.switchActiveProfile(studentB.getId());
        assertThat(calculationService.calculateForActiveProfile().policyExplicitlySelected()).isFalse();
    }
}
