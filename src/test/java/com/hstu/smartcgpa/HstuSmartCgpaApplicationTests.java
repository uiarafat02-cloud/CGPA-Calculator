package com.hstu.smartcgpa;

import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.RepeatPolicyConfigurationRepository;
import com.hstu.smartcgpa.repository.SemesterRepository;
import com.hstu.smartcgpa.repository.StudentProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HstuSmartCgpaApplicationTests {

    @Autowired
    private GradeConfigurationRepository gradeConfigurationRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    @Autowired
    private RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Test
    void seedsInitialHstuGradingScalePendingVerification() {
        List<GradeConfiguration> grades = gradeConfigurationRepository.findAllByOrderByDisplayOrderAsc();
        assertThat(grades).hasSize(10);
        assertThat(grades.get(0).getLetterGrade()).isEqualTo("A+");
        assertThat(grades.get(0).getGradePoint()).isEqualByComparingTo("4.00");
        assertThat(grades.get(9).getLetterGrade()).isEqualTo("F");
        assertThat(grades.get(9).getGradePoint()).isEqualByComparingTo("0.00");
        assertThat(grades).allMatch(GradeConfiguration::isPendingVerification);
    }

    @Test
    void seedsDefaultProfileAndUnverifiedRepeatPolicyWithoutAutoSelection() {
        StudentProfile profile = studentProfileRepository.findFirstByActiveProfileTrueOrderByIdAsc()
                .orElseThrow();
        RepeatPolicyConfiguration policy = repeatPolicyConfigurationRepository
                .findByStudentProfileId(profile.getId())
                .orElseThrow();

        assertThat(policy.getPolicyType()).isNull();
        assertThat(policy.isOfficialPolicyVerified()).isFalse();
        assertThat(policy.getWarningMessage())
                .isEqualTo("Repeat course calculation policy is not yet verified against the official HSTU curriculum.");
    }

    @Test
    void supportsSameLevelAndSemesterAcrossMultipleAcademicYears() {
        StudentProfile profile = studentProfileRepository.findFirstByActiveProfileTrueOrderByIdAsc()
                .orElseThrow();

        Semester firstAttemptSem = new Semester();
        firstAttemptSem.setStudentProfile(profile);
        firstAttemptSem.setLevelNumber(1);
        firstAttemptSem.setSemesterNumber(1);
        firstAttemptSem.setAcademicYear(2024);
        firstAttemptSem.setPublicationStatus(PublicationStatus.fromRaw("Publish"));

        Course mee2024 = new Course();
        mee2024.setSerialNumber(4);
        mee2024.setExternalRecordId("173286");
        mee2024.setCourseCode("MEE 101");
        mee2024.setCourseName("Basic Mechanical Engineering");
        mee2024.setCredit(new BigDecimal("3.00"));
        mee2024.setCourseType(CourseType.THEORETICAL);
        mee2024.setRepeatStatus(RepeatStatus.RE_ENROLLED);
        mee2024.setLetterGrade("D");
        mee2024.setGradePoint(new BigDecimal("2.00"));
        mee2024.setPublicationStatus(PublicationStatus.PUBLISHED);
        firstAttemptSem.addCourse(mee2024);

        Semester repeatSem = new Semester();
        repeatSem.setStudentProfile(profile);
        repeatSem.setLevelNumber(1);
        repeatSem.setSemesterNumber(1);
        repeatSem.setAcademicYear(2026);
        repeatSem.setPublicationStatus(PublicationStatus.fromRaw("Unpublished"));

        Course mee2026 = new Course();
        mee2026.setSerialNumber(1);
        mee2026.setExternalRecordId("362722");
        mee2026.setCourseCode("MEE 101");
        mee2026.setCourseName("Basic Mechanical Engineering");
        mee2026.setCredit(new BigDecimal("3.00"));
        mee2026.setCourseType(CourseType.THEORETICAL);
        mee2026.setRepeatStatus(RepeatStatus.REPEAT);
        mee2026.setLetterGrade(null);
        mee2026.setGradePoint(null);
        mee2026.setPublicationStatus(PublicationStatus.UNPUBLISHED);
        repeatSem.addCourse(mee2026);

        semesterRepository.saveAll(List.of(firstAttemptSem, repeatSem));

        List<Semester> saved = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getPublicationStatus()).isEqualTo(PublicationStatus.PUBLISHED);
        assertThat(saved.get(1).getCourses().get(0).getGradePoint()).isNull();
    }
}
