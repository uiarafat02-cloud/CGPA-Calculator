package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.exception.ResourceNotFoundException;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.RepeatPolicyConfigurationRepository;
import com.hstu.smartcgpa.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AcademicContextService {

    private final StudentProfileRepository studentProfileRepository;
    private final GradeConfigurationRepository gradeConfigurationRepository;
    private final RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository;

    public AcademicContextService(
            StudentProfileRepository studentProfileRepository,
            GradeConfigurationRepository gradeConfigurationRepository,
            RepeatPolicyConfigurationRepository repeatPolicyConfigurationRepository
    ) {
        this.studentProfileRepository = studentProfileRepository;
        this.gradeConfigurationRepository = gradeConfigurationRepository;
        this.repeatPolicyConfigurationRepository = repeatPolicyConfigurationRepository;
    }

    public StudentProfile getActiveProfile() {
        return studentProfileRepository.findFirstByActiveProfileTrueOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("No active student profile found."));
    }

    public RepeatPolicyConfiguration getRepeatPolicy(Long studentProfileId) {
        return repeatPolicyConfigurationRepository.findByStudentProfileId(studentProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Repeat policy configuration not found."));
    }

    public List<GradeConfiguration> getGradingScale() {
        return gradeConfigurationRepository.findByActiveTrueOrderByDisplayOrderAsc();
    }
}
