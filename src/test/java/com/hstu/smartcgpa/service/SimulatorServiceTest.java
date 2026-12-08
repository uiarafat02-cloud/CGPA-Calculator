package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.calculator.CgpaCalculatorEngine;
import com.hstu.smartcgpa.dto.SimulationResultDto;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.SemesterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SimulatorServiceTest {

    @Mock
    private AcademicContextService academicContextService;
    @Mock
    private SemesterRepository semesterRepository;

    @Test
    void whatIfSimulationDoesNotMutateDatabaseAndComputesNewCgpa() {
        StudentProfile profile = new StudentProfile();
        profile.setId(1L);
        profile.setTargetCgpa(new BigDecimal("3.50"));

        RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
        policy.setPolicyType(RepeatPolicyType.COUNT_ALL_ATTEMPTS);

        Semester sem = new Semester();
        sem.setId(10L);
        sem.setLevelNumber(1);
        sem.setSemesterNumber(1);
        sem.setAcademicYear(2024);
        sem.setPublicationStatus(PublicationStatus.PUBLISHED);

        Course c1 = new Course();
        c1.setId(101L);
        c1.setCourseCode("CSE 101");
        c1.setCourseName("Fundamentals");
        c1.setCredit(new BigDecimal("3.00"));
        c1.setCourseType(CourseType.THEORETICAL);
        c1.setRepeatStatus(RepeatStatus.REGULAR);
        c1.setLetterGrade("B");
        c1.setGradePoint(new BigDecimal("3.00"));
        c1.setPublicationStatus(PublicationStatus.PUBLISHED);

        Course c2 = new Course();
        c2.setId(102L);
        c2.setCourseCode("CSE 102");
        c2.setCourseName("Programming");
        c2.setCredit(new BigDecimal("3.00"));
        c2.setCourseType(CourseType.THEORETICAL);
        c2.setRepeatStatus(RepeatStatus.REGULAR);
        c2.setLetterGrade(null);
        c2.setGradePoint(null);
        c2.setPublicationStatus(PublicationStatus.UNPUBLISHED);

        sem.addCourse(c1);
        sem.addCourse(c2);

        GradeConfiguration gB = new GradeConfiguration();
        gB.setLetterGrade("B");
        gB.setGradePoint(new BigDecimal("3.00"));
        GradeConfiguration gAPlus = new GradeConfiguration();
        gAPlus.setLetterGrade("A+");
        gAPlus.setGradePoint(new BigDecimal("4.00"));

        when(academicContextService.getActiveProfile()).thenReturn(profile);
        when(academicContextService.getRepeatPolicy(1L)).thenReturn(policy);
        when(academicContextService.getGradingScale()).thenReturn(List.of(gAPlus, gB));
        when(semesterRepository.findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(1L))
                .thenReturn(List.of(sem));

        CgpaCalculatorEngine engine = new CgpaCalculatorEngine();
        AcademicCalculationService calcService = new AcademicCalculationService(academicContextService, semesterRepository, engine);
        SimulatorService simulatorService = new SimulatorService(academicContextService, calcService, semesterRepository, engine);

        SimulationResultDto sim = simulatorService.simulateForActiveProfile(Map.of(102L, "A+"));

        assertEquals(new BigDecimal("3.00"), sim.actualSummary().overallCgpa());
        assertEquals(new BigDecimal("3.50"), sim.simulatedSummary().overallCgpa());
        assertEquals(new BigDecimal("0.50"), sim.cgpaDelta());
        assertEquals(1, sim.modifiedCourseCount());
        assertTrue(sim.meetsTargetAfterSimulation());
        // Original entities unchanged
        assertEquals(null, c2.getLetterGrade());
        assertEquals(PublicationStatus.UNPUBLISHED, c2.getPublicationStatus());
    }
}
