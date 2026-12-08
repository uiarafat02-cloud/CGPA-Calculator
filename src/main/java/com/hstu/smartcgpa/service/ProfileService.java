package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.exception.ResourceNotFoundException;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.CourseRepository;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.RepeatPolicyConfigurationRepository;
import com.hstu.smartcgpa.repository.StudentProfileRepository;
import com.hstu.smartcgpa.util.HtmlSanitizerUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ProfileService {

    private static final BigDecimal MAX_PROGRAM_CREDITS = new BigDecimal("300.00");
    private static final BigDecimal MAX_GRADE_POINT = new BigDecimal("4.00");

    private final StudentProfileRepository studentProfileRepository;
    private final RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository;
    private final GradeConfigurationRepository gradeConfigurationRepository;
    private final CourseRepository courseRepository;

    public ProfileService(
            StudentProfileRepository studentProfileRepository,
            RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository,
            GradeConfigurationRepository gradeConfigurationRepository,
            CourseRepository courseRepository
    ) {
        this.studentProfileRepository = studentProfileRepository;
        this.repeatPolicyConfigurationRepository = repeatPolicyConfigurationRepository;
        this.gradeConfigurationRepository = gradeConfigurationRepository;
        this.courseRepository = courseRepository;
    }

    @Transactional(readOnly = true)
    public List<StudentProfile> getAllProfiles() {
        return studentProfileRepository.findAllByOrderByIdAsc();
    }

    @Transactional
    public StudentProfile createProfile(
            String fullName,
            String studentId,
            String department,
            String faculty,
            String academicSession,
            BigDecimal totalProgramCredits,
            BigDecimal targetCgpa
    ) {
        String cleanName = HtmlSanitizerUtils.cleanPlainText(fullName);
        String cleanDept = HtmlSanitizerUtils.cleanPlainText(department);
        String cleanSession = HtmlSanitizerUtils.cleanPlainText(academicSession);
        if (cleanName.isBlank() || cleanDept.isBlank() || cleanSession.isBlank()) {
            throw new IllegalArgumentException("Student name, department, and session are required.");
        }
        BigDecimal effectiveCredits = totalProgramCredits != null ? totalProgramCredits : new BigDecimal("160.00");
        BigDecimal effectiveTarget = targetCgpa != null ? targetCgpa : new BigDecimal("3.50");
        validateProgramMetrics(effectiveCredits, effectiveTarget);

        deactivateAllProfiles();

        StudentProfile profile = new StudentProfile();
        profile.setFullName(cleanName);
        profile.setStudentId(HtmlSanitizerUtils.cleanPlainText(studentId));
        profile.setDepartment(cleanDept);
        profile.setFaculty(HtmlSanitizerUtils.cleanPlainText(faculty));
        profile.setAcademicSession(cleanSession);
        profile.setTotalProgramCredits(effectiveCredits.setScale(2, RoundingMode.HALF_UP));
        profile.setTargetCgpa(effectiveTarget.setScale(2, RoundingMode.HALF_UP));
        profile.setActiveProfile(true);

        StudentProfile saved = studentProfileRepository.save(profile);

        RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
        policy.setStudentProfile(saved);
        policy.setPolicyType(null);
        policy.setOfficialPolicyVerified(false);
        policy.setWarningMessage(RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE);
        repeatPolicyConfigurationRepository.save(policy);

        return saved;
    }

    @Transactional
    public StudentProfile updateActiveProfile(
            Long profileId,
            String fullName,
            String studentId,
            String department,
            String faculty,
            String academicSession,
            BigDecimal totalProgramCredits,
            BigDecimal targetCgpa
    ) {
        StudentProfile profile = studentProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + profileId));

        String cleanName = HtmlSanitizerUtils.cleanPlainText(fullName);
        String cleanDept = HtmlSanitizerUtils.cleanPlainText(department);
        String cleanSession = HtmlSanitizerUtils.cleanPlainText(academicSession);
        if (cleanName.isBlank() || cleanDept.isBlank() || cleanSession.isBlank()) {
            throw new IllegalArgumentException("Student name, department, and session are required.");
        }
        BigDecimal effectiveCredits = totalProgramCredits != null ? totalProgramCredits : profile.getTotalProgramCredits();
        BigDecimal effectiveTarget = targetCgpa != null ? targetCgpa : profile.getTargetCgpa();
        validateProgramMetrics(effectiveCredits, effectiveTarget);

        profile.setFullName(cleanName);
        profile.setStudentId(HtmlSanitizerUtils.cleanPlainText(studentId));
        profile.setDepartment(cleanDept);
        profile.setFaculty(HtmlSanitizerUtils.cleanPlainText(faculty));
        profile.setAcademicSession(cleanSession);
        profile.setTotalProgramCredits(effectiveCredits.setScale(2, RoundingMode.HALF_UP));
        profile.setTargetCgpa(effectiveTarget.setScale(2, RoundingMode.HALF_UP));

        return studentProfileRepository.save(profile);
    }

    @Transactional
    public void switchActiveProfile(Long profileId) {
        StudentProfile target = studentProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + profileId));
        deactivateAllProfiles();
        target.setActiveProfile(true);
        studentProfileRepository.save(target);
    }

    @Transactional
    public void updateRepeatPolicy(Long profileId, RepeatPolicyType policyType) {
        RepeatPolicyConfiguration config = repeatPolicyConfigurationRepository.findByStudentProfileId(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Repeat policy config not found for profile " + profileId));
        config.setPolicyType(policyType);
        config.setOfficialPolicyVerified(false);
        config.setWarningMessage(RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE);
        repeatPolicyConfigurationRepository.save(config);
    }

    @Transactional
    public void updateTargetCgpa(Long profileId, BigDecimal targetCgpa) {
        if (targetCgpa == null || targetCgpa.compareTo(BigDecimal.ZERO) < 0 || targetCgpa.compareTo(MAX_GRADE_POINT) > 0) {
            throw new IllegalArgumentException("Target CGPA must be between 0.00 and 4.00.");
        }
        StudentProfile profile = studentProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found: " + profileId));
        profile.setTargetCgpa(targetCgpa.setScale(2, RoundingMode.HALF_UP));
        studentProfileRepository.save(profile);
    }

    @Transactional
    public void updateGradePoint(Long gradeConfigId, BigDecimal gradePoint, boolean pendingVerification) {
        GradeConfiguration config = gradeConfigurationRepository.findById(gradeConfigId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade configuration not found: " + gradeConfigId));
        if (gradePoint == null || gradePoint.compareTo(BigDecimal.ZERO) < 0 || gradePoint.compareTo(MAX_GRADE_POINT) > 0) {
            throw new IllegalArgumentException("Grade point must be between 0.00 and 4.00.");
        }
        BigDecimal normalizedPoint = gradePoint.setScale(2, RoundingMode.HALF_UP);
        config.setGradePoint(normalizedPoint);
        config.setPendingVerification(pendingVerification);
        gradeConfigurationRepository.save(config);

        if (config.getLetterGrade() != null && !config.getLetterGrade().isBlank()) {
            List<Course> affectedCourses = courseRepository.findByLetterGradeIgnoreCase(config.getLetterGrade().trim());
            for (Course course : affectedCourses) {
                course.setGradePoint(normalizedPoint);
            }
            if (!affectedCourses.isEmpty()) {
                courseRepository.saveAll(affectedCourses);
            }
        }
    }

    private void validateProgramMetrics(BigDecimal credits, BigDecimal targetCgpa) {
        if (credits == null || credits.compareTo(BigDecimal.ONE) < 0 || credits.compareTo(MAX_PROGRAM_CREDITS) > 0) {
            throw new IllegalArgumentException("Total program credits must be between 1.00 and 300.00.");
        }
        if (targetCgpa == null || targetCgpa.compareTo(BigDecimal.ZERO) < 0 || targetCgpa.compareTo(MAX_GRADE_POINT) > 0) {
            throw new IllegalArgumentException("Target CGPA must be between 0.00 and 4.00.");
        }
    }

    private void deactivateAllProfiles() {
        List<StudentProfile> all = studentProfileRepository.findAll();
        for (StudentProfile p : all) {
            if (p.isActiveProfile()) {
                p.setActiveProfile(false);
                studentProfileRepository.save(p);
            }
        }
    }
}
