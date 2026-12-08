package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.calculator.CalculableCourse;
import com.hstu.smartcgpa.calculator.CgpaCalculatorEngine;
import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.calculator.SemesterCalculationSummary;
import com.hstu.smartcgpa.calculator.TargetCgpaProjection;
import com.hstu.smartcgpa.dto.DashboardChartDataDto;
import com.hstu.smartcgpa.dto.DashboardSemesterCardDto;
import com.hstu.smartcgpa.dto.PlannerSemesterRowDto;
import com.hstu.smartcgpa.dto.TargetPlannerFormDto;
import com.hstu.smartcgpa.dto.TargetPlannerResultDto;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.SemesterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AcademicCalculationService {

    private final AcademicContextService academicContextService;
    private final SemesterRepository semesterRepository;
    private final CgpaCalculatorEngine calculatorEngine;

    public AcademicCalculationService(
            AcademicContextService academicContextService,
            SemesterRepository semesterRepository,
            CgpaCalculatorEngine calculatorEngine
    ) {
        this.academicContextService = academicContextService;
        this.semesterRepository = semesterRepository;
        this.calculatorEngine = calculatorEngine;
    }

    public OverallAcademicSummary calculateForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        List<Semester> semesters = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());

        List<CalculableCourse> calculableCourses = toCalculableCourses(semesters);
        StringBuilder hints = new StringBuilder();
        if (profile.getDepartment() != null) hints.append(profile.getDepartment()).append(' ');
        if (profile.getFaculty() != null) hints.append(profile.getFaculty()).append(' ');
        for (Semester sem : semesters) {
            if (sem.getProgramTitle() != null) hints.append(sem.getProgramTitle()).append(' ');
        }
        return calculatorEngine.calculateOverall(calculableCourses, repeatPolicy.getPolicyType(), hints.toString());
    }

    public SemesterCalculationSummary findSemesterSummary(OverallAcademicSummary overall, Semester semester) {
        return overall.semesterSummaries().stream()
                .filter(s -> s.levelNumber().equals(semester.getLevelNumber())
                        && s.semesterNumber().equals(semester.getSemesterNumber())
                        && s.academicYear().equals(semester.getAcademicYear()))
                .findFirst()
                .orElse(null);
    }

    public List<DashboardSemesterCardDto> buildEightSemesterCards(
            List<Semester> storedSemesters,
            OverallAcademicSummary overall
    ) {
        int maxLevel = Math.max(4, storedSemesters.stream()
                .mapToInt(s -> s.getLevelNumber() != null ? s.getLevelNumber() : 1)
                .max()
                .orElse(4));
        List<DashboardSemesterCardDto> cards = new ArrayList<>(maxLevel * 2);
        for (int level = 1; level <= maxLevel; level++) {
            for (int semNum = 1; semNum <= 2; semNum++) {
                final int lvl = level;
                final int sem = semNum;
                String roman = sem == 2 ? "II" : "I";
                String name = "Level " + lvl + " Semester " + roman;

                List<Semester> matchingStored = storedSemesters.stream()
                        .filter(s -> s.getLevelNumber() == lvl && s.getSemesterNumber() == sem)
                        .toList();

                List<SemesterCalculationSummary> matchingCalculated = overall.semesterSummaries().stream()
                        .filter(s -> s.levelNumber() == lvl && s.semesterNumber() == sem)
                        .toList();

                if (matchingStored.isEmpty()) {
                    if (lvl <= 4) {
                        cards.add(new DashboardSemesterCardDto(
                                lvl, sem, name, null, 0, null, new BigDecimal("0.00"),
                                BigDecimal.ZERO, null, null, "Not Recorded", 0, "Not Recorded"
                        ));
                    }
                } else {
                    Semester latestStored = matchingStored.get(matchingStored.size() - 1);
                    Semester preferredStored = matchingStored.stream()
                            .filter(s -> s.getPublicationStatus() == com.hstu.smartcgpa.model.PublicationStatus.PUBLISHED)
                            .reduce((first, second) -> second)
                            .orElse(latestStored);
                    SemesterCalculationSummary latestWithGpa = matchingCalculated.stream()
                            .filter(s -> s.sgpa() != null)
                            .reduce((first, second) -> second)
                            .orElse(matchingCalculated.isEmpty() ? null : matchingCalculated.get(matchingCalculated.size() - 1));

                    BigDecimal totalCredits = matchingCalculated.stream()
                            .map(SemesterCalculationSummary::registeredCredits)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    int totalCourses = matchingCalculated.stream()
                            .mapToInt(SemesterCalculationSummary::totalCourseCount)
                            .sum();
                    boolean anyPublished = matchingCalculated.stream()
                            .anyMatch(s -> s.publishedGradedCourseCount() > 0);

                    cards.add(new DashboardSemesterCardDto(
                            lvl,
                            sem,
                            name,
                            preferredStored.getId(),
                            matchingStored.size(),
                            latestWithGpa != null ? latestWithGpa.sgpa() : null,
                            totalCredits,
                            latestWithGpa != null ? latestWithGpa.passedCredits() : BigDecimal.ZERO,
                            latestWithGpa != null ? latestWithGpa.passPercentage() : null,
                            latestWithGpa != null ? latestWithGpa.promoted() : null,
                            latestWithGpa != null ? latestWithGpa.promotionStatus() : "Result Pending",
                            totalCourses,
                            anyPublished ? "Published" : "Unpublished"
                    ));
                }
            }
        }
        return cards;
    }

    public DashboardChartDataDto buildChartData(StudentProfile profile, OverallAcademicSummary overall) {
        List<String> labels = new ArrayList<>();
        List<BigDecimal> sgpas = new ArrayList<>();
        List<BigDecimal> cumulativeCgpas = new ArrayList<>();

        for (SemesterCalculationSummary sem : overall.semesterSummaries()) {
            if (sem.sgpa() != null) {
                labels.add(sem.displayLabel());
                sgpas.add(sem.sgpa());
                cumulativeCgpas.add(sem.cumulativeCgpaAfterSemester());
            }
        }

        BigDecimal totalProgramCredits = profile.getTotalProgramCredits() != null
                ? profile.getTotalProgramCredits()
                : new BigDecimal("160.00");
        BigDecimal completed = overall.totalIncludedCredits();
        BigDecimal remaining = totalProgramCredits.subtract(completed).max(BigDecimal.ZERO);
        BigDecimal targetCgpa = profile.getTargetCgpa() != null ? profile.getTargetCgpa() : new BigDecimal("3.50");

        return new DashboardChartDataDto(
                labels,
                sgpas,
                cumulativeCgpas,
                completed,
                remaining,
                overall.overallCgpa(),
                targetCgpa
        );
    }

    public TargetPlannerFormDto buildDefaultTargetPlannerForm(StudentProfile profile, OverallAcademicSummary summary) {
        TargetPlannerFormDto form = new TargetPlannerFormDto();
        BigDecimal completed = summary.totalIncludedCredits() != null ? summary.totalIncludedCredits() : BigDecimal.ZERO;
        BigDecimal qp = summary.totalQualityPoints() != null ? summary.totalQualityPoints() : BigDecimal.ZERO;
        BigDecimal totalProgram = profile.getTotalProgramCredits() != null
                ? profile.getTotalProgramCredits()
                : new BigDecimal("160.00");
        BigDecimal remaining = totalProgram.subtract(completed).max(BigDecimal.ZERO);

        form.setCurrentCompletedCredits(completed.setScale(2, RoundingMode.HALF_UP));
        form.setCurrentQualityPoints(qp.setScale(2, RoundingMode.HALF_UP));
        form.setTargetCgpa(profile.getTargetCgpa() != null ? profile.getTargetCgpa() : new BigDecimal("3.50"));
        form.setCustomTotalRemainingCredits(remaining.setScale(2, RoundingMode.HALF_UP));
        form.setUseCustomSemesterCredits(true);

        int remCount = Math.max(1, summary.remainingSemestersCount());
        int startIndex = Math.max(0, 8 - remCount);
        BigDecimal[] suggestedWeights = new BigDecimal[remCount];
        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal base = remaining.divide(BigDecimal.valueOf(remCount), 2, RoundingMode.DOWN);
            BigDecimal allocated = base.multiply(BigDecimal.valueOf(remCount));
            BigDecimal diff = remaining.subtract(allocated);
            for (int i = 0; i < remCount; i++) {
                suggestedWeights[i] = (i == 0) ? base.add(diff) : base;
            }
        } else {
            for (int i = 0; i < remCount; i++) {
                suggestedWeights[i] = new BigDecimal("20.00");
            }
        }

        List<PlannerSemesterRowDto> rows = new ArrayList<>();
        for (int i = 0; i < remCount; i++) {
            int slot = Math.min(7, startIndex + i);
            int level = (slot / 2) + 1;
            int sem = (slot % 2) + 1;
            String roman = sem == 2 ? "II" : "I";
            rows.add(new PlannerSemesterRowDto(
                    "Level " + level + " Semester " + roman,
                    suggestedWeights[i].setScale(2, RoundingMode.HALF_UP),
                    null
            ));
        }
        form.setFutureSemesters(rows);
        return form;
    }

    public TargetPlannerResultDto calculateTargetPlanner(TargetPlannerFormDto form) {
        BigDecimal completed = form.getCurrentCompletedCredits() != null
                ? form.getCurrentCompletedCredits().max(BigDecimal.ZERO)
                : BigDecimal.ZERO;
        BigDecimal qp = form.getCurrentQualityPoints() != null
                ? form.getCurrentQualityPoints().max(BigDecimal.ZERO)
                : BigDecimal.ZERO;
        BigDecimal target = form.getTargetCgpa() != null ? form.getTargetCgpa() : new BigDecimal("3.50");

        BigDecimal customSumCredits = BigDecimal.ZERO;
        BigDecimal customPlannedCreditsWithGpa = BigDecimal.ZERO;
        BigDecimal customPlannedQp = BigDecimal.ZERO;

        if (form.getFutureSemesters() != null) {
            for (PlannerSemesterRowDto row : form.getFutureSemesters()) {
                if (row == null || row.getCredits() == null || row.getCredits().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                customSumCredits = customSumCredits.add(row.getCredits());
                if (row.getExpectedSgpa() != null && row.getExpectedSgpa().compareTo(BigDecimal.ZERO) >= 0) {
                    customPlannedCreditsWithGpa = customPlannedCreditsWithGpa.add(row.getCredits());
                    customPlannedQp = customPlannedQp.add(row.getCredits().multiply(row.getExpectedSgpa()));
                }
            }
        }

        BigDecimal effectiveRemaining = (form.isUseCustomSemesterCredits() && customSumCredits.compareTo(BigDecimal.ZERO) > 0)
                ? customSumCredits
                : (form.getCustomTotalRemainingCredits() != null
                ? form.getCustomTotalRemainingCredits().max(BigDecimal.ZERO)
                : BigDecimal.ZERO);

        BigDecimal maxScalePoint = academicContextService.getGradingScale().stream()
                .map(GradeConfiguration::getGradePoint)
                .filter(java.util.Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(new BigDecimal("4.00"));

        TargetCgpaProjection projection = calculatorEngine.calculateTargetProjection(
                completed, qp, effectiveRemaining, target, maxScalePoint
        );

        BigDecimal weightedCgpa = null;
        boolean customAchieves = false;
        if (customPlannedCreditsWithGpa.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal totalCredits = completed.add(customPlannedCreditsWithGpa);
            BigDecimal totalQp = qp.add(customPlannedQp);
            if (totalCredits.compareTo(BigDecimal.ZERO) > 0) {
                weightedCgpa = totalQp.divide(totalCredits, 2, RoundingMode.HALF_UP);
                customAchieves = weightedCgpa.compareTo(target) >= 0;
            }
        }

        return new TargetPlannerResultDto(
                projection,
                customPlannedCreditsWithGpa.setScale(2, RoundingMode.HALF_UP),
                weightedCgpa,
                customAchieves
        );
    }

    public List<CalculableCourse> toCalculableCourses(List<Semester> semesters) {
        List<CalculableCourse> result = new ArrayList<>();
        for (Semester semester : semesters) {
            for (Course course : semester.getCourses()) {
                result.add(new CalculableCourse(
                        course.getId(),
                        course.getCourseCode(),
                        course.getCourseName(),
                        course.getCredit(),
                        semester.getLevelNumber(),
                        semester.getSemesterNumber(),
                        semester.getAcademicYear(),
                        course.getRepeatStatus(),
                        course.getEffectiveLetterGrade(),
                        course.getEffectiveGradePoint(),
                        course.getPublicationStatus(),
                        course.isManuallyIncludedInCgpa(),
                        course.getResolvedOriginalLetterGrade(),
                        course.getResolvedOriginalGradePoint(),
                        course.getExamType(),
                        course.getReExamLetterGrade(),
                        course.getReExamGradePoint()
                ));
            }
        }
        return result;
    }
}
