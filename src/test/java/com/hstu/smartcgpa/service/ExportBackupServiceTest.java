package com.hstu.smartcgpa.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hstu.smartcgpa.calculator.CgpaCalculatorEngine;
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
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExportBackupServiceTest {

    @Mock
    private AcademicContextService academicContextService;
    @Mock
    private ProfileService profileService;
    @Mock
    private SemesterRepository semesterRepository;

    @Test
    void exportsValidCsvWithFormulaNeutralizationAndValidPdf() {
        StudentProfile profile = buildSampleProfile();
        RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
        policy.setPolicyType(RepeatPolicyType.REPLACE_WITH_LATEST);
        Semester sem = buildSampleSemester(profile);

        when(academicContextService.getActiveProfile()).thenReturn(profile);
        when(academicContextService.getRepeatPolicy(1L)).thenReturn(policy);
        when(semesterRepository.findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(1L))
                .thenReturn(List.of(sem));

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        AcademicCalculationService calc = new AcademicCalculationService(
                academicContextService, semesterRepository, new CgpaCalculatorEngine()
        );
        ExportBackupService service = new ExportBackupService(
                academicContextService, calc, profileService, semesterRepository, new CourseInputValidator(), mapper
        );

        String csv = new String(service.exportCsvForActiveProfile(), StandardCharsets.UTF_8);
        assertTrue(csv.contains("Student Name,Student ID,Department,Session,Overall CGPA"));
        assertTrue(csv.contains("CSE 101"));
        assertEquals("\"'=cmd()\"", service.csvCell("=cmd()"));

        byte[] pdfBytes = service.exportPdfForActiveProfile();
        assertTrue(pdfBytes.length > 100);
        assertEquals("%PDF", new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    void exportsAndImportsJsonBackupRoundTrip() {
        StudentProfile profile = buildSampleProfile();
        RepeatPolicyConfiguration policy = new RepeatPolicyConfiguration();
        policy.setPolicyType(RepeatPolicyType.KEEP_BEST_GRADE);
        Semester sem = buildSampleSemester(profile);

        GradeConfiguration aPlus = new GradeConfiguration();
        aPlus.setLetterGrade("A+");
        aPlus.setGradePoint(new BigDecimal("4.00"));

        when(academicContextService.getActiveProfile()).thenReturn(profile);
        when(academicContextService.getRepeatPolicy(1L)).thenReturn(policy);
        when(academicContextService.getGradingScale()).thenReturn(List.of(aPlus));
        when(semesterRepository.findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(1L))
                .thenReturn(List.of(sem));
        when(profileService.createProfile(any(), any(), any(), any(), any(), any(), any())).thenReturn(profile);
        when(semesterRepository.save(any(Semester.class))).thenAnswer(inv -> inv.getArgument(0));

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        AcademicCalculationService calc = new AcademicCalculationService(
                academicContextService, semesterRepository, new CgpaCalculatorEngine()
        );
        ExportBackupService service = new ExportBackupService(
                academicContextService, calc, profileService, semesterRepository, new CourseInputValidator(), mapper
        );

        byte[] jsonBytes = service.exportJsonBackupForActiveProfile();
        MockMultipartFile file = new MockMultipartFile(
                "backupFile", "hstu-backup.json", "application/json", jsonBytes
        );

        StudentProfile restored = service.importJsonBackup(file, true);
        assertEquals("Test Student", restored.getFullName());
    }

    private StudentProfile buildSampleProfile() {
        StudentProfile p = new StudentProfile();
        p.setId(1L);
        p.setFullName("Test Student");
        p.setStudentId("2402001");
        p.setDepartment("CSE");
        p.setAcademicSession("2023-2024");
        p.setTotalProgramCredits(new BigDecimal("160.00"));
        p.setTargetCgpa(new BigDecimal("3.50"));
        return p;
    }

    private Semester buildSampleSemester(StudentProfile p) {
        Semester s = new Semester();
        s.setId(10L);
        s.setStudentProfile(p);
        s.setLevelNumber(1);
        s.setSemesterNumber(1);
        s.setAcademicYear(2024);
        s.setPublicationStatus(PublicationStatus.PUBLISHED);

        Course c = new Course();
        c.setId(100L);
        c.setCourseCode("CSE 101");
        c.setCourseName("Structured Programming");
        c.setCredit(new BigDecimal("3.00"));
        c.setCourseType(CourseType.THEORETICAL);
        c.setRepeatStatus(RepeatStatus.REGULAR);
        c.setLetterGrade("A+");
        c.setGradePoint(new BigDecimal("4.00"));
        c.setPublicationStatus(PublicationStatus.PUBLISHED);
        s.addCourse(c);
        return s;
    }
}
