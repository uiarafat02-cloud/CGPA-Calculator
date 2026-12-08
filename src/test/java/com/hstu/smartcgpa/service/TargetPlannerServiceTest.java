package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.calculator.CgpaCalculatorEngine;
import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.dto.PlannerSemesterRowDto;
import com.hstu.smartcgpa.dto.TargetPlannerFormDto;
import com.hstu.smartcgpa.dto.TargetPlannerResultDto;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.SemesterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TargetPlannerServiceTest {

    @Mock
    private AcademicContextService academicContextService;
    @Mock
    private SemesterRepository semesterRepository;

    @Test
    void calculatesUnequalFutureSemesterCreditsAndWeightedProjection() {
        GradeConfiguration aPlus = new GradeConfiguration();
        aPlus.setLetterGrade("A+");
        aPlus.setGradePoint(new BigDecimal("4.00"));
        when(academicContextService.getGradingScale()).thenReturn(List.of(aPlus));

        AcademicCalculationService service = new AcademicCalculationService(
                academicContextService,
                semesterRepository,
                new CgpaCalculatorEngine()
        );

        TargetPlannerFormDto form = new TargetPlannerFormDto();
        form.setCurrentCompletedCredits(new BigDecimal("38.25"));
        form.setCurrentQualityPoints(new BigDecimal("115.50"));
        form.setTargetCgpa(new BigDecimal("3.40"));
        form.setUseCustomSemesterCredits(true);
        form.setFutureSemesters(List.of(
                new PlannerSemesterRowDto("Level 2 Semester II", new BigDecimal("21.75"), new BigDecimal("3.75")),
                new PlannerSemesterRowDto("Level 3 Semester I", new BigDecimal("18.00"), new BigDecimal("3.50"))
        ));

        TargetPlannerResultDto result = service.calculateTargetPlanner(form);

        assertEquals(new BigDecimal("39.75"), result.projection().remainingCredits());
        assertEquals(new BigDecimal("78.00"), result.projection().finalTotalCredits());
        assertTrue(result.projection().achievable());
        // (115.50 + 21.75*3.75 + 18.00*3.50) / (38.25 + 39.75) = (115.50 + 81.5625 + 63.00) / 78 = 260.0625 / 78 = 3.33
        assertEquals(new BigDecimal("3.33"), result.customPlanWeightedCgpa());
        assertFalse(result.customPlanAchievesTarget());
    }

    @Test
    void buildsDefaultPlannerFormForActiveStudent() {
        StudentProfile profile = new StudentProfile();
        profile.setId(1L);
        profile.setTotalProgramCredits(new BigDecimal("160.00"));
        profile.setTargetCgpa(new BigDecimal("3.60"));

        RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
        policy.setPolicyType(RepeatPolicyType.COUNT_ALL_ATTEMPTS);

        AcademicCalculationService service = new AcademicCalculationService(
                academicContextService,
                semesterRepository,
                new CgpaCalculatorEngine()
        );

        OverallAcademicSummary summary = new CgpaCalculatorEngine().calculateOverall(List.of(), RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        TargetPlannerFormDto form = service.buildDefaultTargetPlannerForm(profile, summary);

        assertEquals(8, form.getFutureSemesters().size());
        assertEquals(new BigDecimal("160.00"), form.getCustomTotalRemainingCredits());
        assertEquals(new BigDecimal("3.60"), form.getTargetCgpa());
    }
}
