package com.hstu.smartcgpa.config;

import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.RepeatPolicyConfigurationRepository;
import com.hstu.smartcgpa.repository.StudentProfileRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
public class DataInitializer implements ApplicationRunner {

    private final GradeConfigurationRepository gradeConfigurationRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository;

    public DataInitializer(
            GradeConfigurationRepository gradeConfigurationRepository,
            StudentProfileRepository studentProfileRepository,
            RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository
    ) {
        this.gradeConfigurationRepository = gradeConfigurationRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.repeatPolicyConfigurationRepository = repeatPolicyConfigurationRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        Files.createDirectories(Path.of("./data"));
        seedDefaultGradingScale();
        seedDefaultProfileAndPolicy();
    }

    private void seedDefaultGradingScale() {
        if (gradeConfigurationRepository.count() > 0) {
            return;
        }
        List<GradeConfiguration> defaults = List.of(
                new GradeConfiguration("A+", new BigDecimal("4.00"), 1),
                new GradeConfiguration("A", new BigDecimal("3.75"), 2),
                new GradeConfiguration("A-", new BigDecimal("3.50"), 3),
                new GradeConfiguration("B+", new BigDecimal("3.25"), 4),
                new GradeConfiguration("B", new BigDecimal("3.00"), 5),
                new GradeConfiguration("B-", new BigDecimal("2.75"), 6),
                new GradeConfiguration("C+", new BigDecimal("2.50"), 7),
                new GradeConfiguration("C", new BigDecimal("2.25"), 8),
                new GradeConfiguration("D", new BigDecimal("2.00"), 9),
                new GradeConfiguration("F", new BigDecimal("0.00"), 10)
        );
        gradeConfigurationRepository.saveAll(defaults);
    }

    private void seedDefaultProfileAndPolicy() {
        StudentProfile profile = studentProfileRepository
                .findFirstByActiveProfileTrueOrderByIdAsc()
                .orElseGet(() -> {
                    StudentProfile created = new StudentProfile();
                    created.setFullName("HSTU Student");
                    created.setDepartment("Not Set");
                    created.setFaculty(null);
                    created.setAcademicSession("Not Set");
                    created.setTotalProgramCredits(new BigDecimal("160.00"));
                    created.setTargetCgpa(new BigDecimal("3.50"));
                    created.setPreferredLanguage("en");
                    created.setThemePreference("light");
                    created.setActiveProfile(true);
                    return studentProfileRepository.save(created);
                });

        if (repeatPolicyConfigurationRepository.findByStudentProfileId(profile.getId()).isEmpty()) {
            RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
            policy.setStudentProfile(profile);
            policy.setPolicyType(null);
            policy.setOfficialPolicyVerified(false);
            policy.setWarningMessage(RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE);
            repeatPolicyConfigurationRepository.save(policy);
        }
    }
}
