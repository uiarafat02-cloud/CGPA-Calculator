package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.calculator.CalculableCourse;
import com.hstu.smartcgpa.calculator.CgpaCalculatorEngine;
import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.calculator.SemesterCalculationSummary;
import com.hstu.smartcgpa.calculator.SimulatedGradeChange;
import com.hstu.smartcgpa.dto.SimulationResultDto;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.SemesterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class SimulatorService {

    private final AcademicContextService academicContextService;
    private final AcademicCalculationService academicCalculationService;
    private final SemesterRepository semesterRepository;
    private final CgpaCalculatorEngine calculatorEngine;

    public SimulatorService(
            AcademicContextService academicContextService,
            AcademicCalculationService academicCalculationService,
            SemesterRepository semesterRepository,
            CgpaCalculatorEngine calculatorEngine
    ) {
        this.academicContextService = academicContextService;
        this.academicCalculationService = academicCalculationService;
        this.semesterRepository = semesterRepository;
        this.calculatorEngine = calculatorEngine;
    }

    @Transactional(readOnly = true)
    public SimulationResultDto simulateForActiveProfile(Map<Long, String> submittedGrades) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration policy = academicContextService.getRepeatPolicy(profile.getId());
        List<Semester> semesters = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
        Map<String, GradeConfiguration> gradeScaleMap = buildGradeScaleMap();

        List<CalculableCourse> actualCourses = academicCalculationService.toCalculableCourses(semesters);
        OverallAcademicSummary actualSummary = calculatorEngine.calculateOverall(actualCourses, policy.getPolicyType());

        Map<Long, SimulatedGradeChange> changes = new HashMap<>();
        Map<Long, String> selectedGrades = new HashMap<>();

        for (Semester semester : semesters) {
            for (Course course : semester.getCourses()) {
                String storedGrade = course.getLetterGrade() != null ? course.getLetterGrade().trim().toUpperCase(Locale.ROOT) : "";
                String requested = submittedGrades != null && submittedGrades.containsKey(course.getId())
                        ? normalizeGrade(submittedGrades.get(course.getId()))
                        : storedGrade;

                selectedGrades.put(course.getId(), requested);

                if (!Objects.equals(storedGrade, requested)) {
                    if (requested.isEmpty()) {
                        changes.put(course.getId(), new SimulatedGradeChange(course.getId(), null, null));
                    } else {
                        GradeConfiguration gc = gradeScaleMap.get(requested);
                        if (gc == null) {
                            throw new IllegalArgumentException("Unknown letter grade in simulation: " + requested);
                        }
                        changes.put(course.getId(), new SimulatedGradeChange(course.getId(), gc.getLetterGrade(), gc.getGradePoint()));
                    }
                }
            }
        }

        OverallAcademicSummary simulatedSummary = changes.isEmpty()
                ? actualSummary
                : calculatorEngine.simulateWhatIf(actualCourses, changes, policy.getPolicyType());

        BigDecimal delta = simulatedSummary.overallCgpa()
                .subtract(actualSummary.overallCgpa())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal target = profile.getTargetCgpa() != null ? profile.getTargetCgpa() : new BigDecimal("3.50");
        boolean meetsTarget = simulatedSummary.overallCgpa().compareTo(target) >= 0;

        return new SimulationResultDto(
                actualSummary,
                simulatedSummary,
                delta,
                changes.size(),
                selectedGrades,
                meetsTarget,
                target,
                indexSemesters(actualSummary),
                indexSemesters(simulatedSummary)
        );
    }

    @Transactional
    public int saveSimulatedGradesToDatabase(Map<Long, String> submittedGrades) {
        if (submittedGrades == null || submittedGrades.isEmpty()) {
            return 0;
        }
        StudentProfile profile = academicContextService.getActiveProfile();
        List<Semester> semesters = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
        Map<String, GradeConfiguration> gradeScaleMap = buildGradeScaleMap();

        int updatedCount = 0;
        for (Semester semester : semesters) {
            boolean semesterTouched = false;
            boolean anyPublishedInSemester = false;

            for (Course course : semester.getCourses()) {
                if (submittedGrades.containsKey(course.getId())) {
                    String storedGrade = course.getLetterGrade() != null
                            ? course.getLetterGrade().trim().toUpperCase(Locale.ROOT)
                            : "";
                    String requested = normalizeGrade(submittedGrades.get(course.getId()));

                    if (!Objects.equals(storedGrade, requested)) {
                        if (requested.isEmpty()) {
                            course.setLetterGrade(null);
                            course.setGradePoint(null);
                            course.setPublicationStatus(PublicationStatus.UNPUBLISHED);
                        } else {
                            GradeConfiguration gc = gradeScaleMap.get(requested);
                            if (gc == null) {
                                throw new IllegalArgumentException("Unknown letter grade: " + requested);
                            }
                            course.setLetterGrade(gc.getLetterGrade());
                            course.setGradePoint(gc.getGradePoint());
                            course.setPublicationStatus(PublicationStatus.PUBLISHED);
                        }
                        updatedCount++;
                        semesterTouched = true;
                    }
                }
                if (course.getPublicationStatus() == PublicationStatus.PUBLISHED && course.getLetterGrade() != null) {
                    anyPublishedInSemester = true;
                }
            }

            if (semesterTouched) {
                semester.setPublicationStatus(anyPublishedInSemester ? PublicationStatus.PUBLISHED : PublicationStatus.UNPUBLISHED);
                semesterRepository.save(semester);
            }
        }
        return updatedCount;
    }

    private Map<String, GradeConfiguration> buildGradeScaleMap() {
        Map<String, GradeConfiguration> map = new HashMap<>();
        for (GradeConfiguration gc : academicContextService.getGradingScale()) {
            if (gc.getLetterGrade() != null) {
                map.put(gc.getLetterGrade().trim().toUpperCase(Locale.ROOT), gc);
            }
        }
        return map;
    }

    private Map<String, SemesterCalculationSummary> indexSemesters(OverallAcademicSummary summary) {
        Map<String, SemesterCalculationSummary> map = new HashMap<>();
        if (summary != null && summary.semesterSummaries() != null) {
            for (SemesterCalculationSummary sem : summary.semesterSummaries()) {
                map.put(sem.levelNumber() + "-" + sem.semesterNumber() + "-" + sem.academicYear(), sem);
            }
        }
        return map;
    }

    private String normalizeGrade(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        return ("-".equals(trimmed)) ? "" : trimmed;
    }
}
