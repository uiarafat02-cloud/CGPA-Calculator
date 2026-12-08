package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.dto.ParsedCourseDto;
import com.hstu.smartcgpa.dto.ParsedSemesterDto;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.parser.MyInfoHtmlParser;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CgpaCalculatorEngineTest {

    private CgpaCalculatorEngine engine;
    private MyInfoHtmlParser parser;
    private List<GradeConfiguration> hstuGrades;

    @BeforeEach
    void setUp() {
        engine = new CgpaCalculatorEngine();
        parser = new MyInfoHtmlParser(new CourseInputValidator());
        hstuGrades = List.of(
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
    }

    @Test
    void calculatesExactCreditWeightedSemesterGpaExample() {
        List<CalculableCourse> courses = List.of(
                course(1L, "CSE 101", "3.00", 1, 1, 2024, RepeatStatus.REGULAR, "A+", "4.00", PublicationStatus.PUBLISHED, true),
                course(2L, "ENG 101", "2.00", 1, 1, 2024, RepeatStatus.REGULAR, "A-", "3.50", PublicationStatus.PUBLISHED, true)
        );

        OverallAcademicSummary summary = engine.calculateOverall(courses, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(summary.totalQualityPoints()).isEqualByComparingTo("19.00");
        assertThat(summary.totalIncludedCredits()).isEqualByComparingTo("5.00");
        assertThat(summary.overallCgpa()).isEqualByComparingTo("3.80");
        assertThat(summary.semesterSummaries().get(0).sgpa()).isEqualByComparingTo("3.80");
    }

    @Test
    void calculatesCreditWeightedOverallCgpaInsteadOfSimpleSemesterAverage() {
        // Sem 1: 3 credits @ 4.00 -> SGPA 4.00
        // Sem 2: 18 credits @ 2.00 -> SGPA 2.00
        // Simple average would wrongly be 3.00; credit-weighted CGPA is (12 + 36) / 21 = 48 / 21 = 2.29
        List<CalculableCourse> courses = List.of(
                course(1L, "CSE 101", "3.00", 1, 1, 2024, RepeatStatus.REGULAR, "A+", "4.00", PublicationStatus.PUBLISHED, true),
                course(2L, "CSE 151", "18.00", 1, 2, 2024, RepeatStatus.REGULAR, "D", "2.00", PublicationStatus.PUBLISHED, true)
        );

        OverallAcademicSummary summary = engine.calculateOverall(courses, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(summary.semesterSummaries().get(0).sgpa()).isEqualByComparingTo("4.00");
        assertThat(summary.semesterSummaries().get(1).sgpa()).isEqualByComparingTo("2.00");
        assertThat(summary.overallCgpa()).isEqualByComparingTo("2.29");
    }

    @Test
    void includesPublishedFailedCourseAsZeroAndExcludesUnpublishedAndMissingGrades() {
        List<CalculableCourse> courses = List.of(
                course(1L, "CSE 101", "3.00", 1, 1, 2024, RepeatStatus.REGULAR, "A+", "4.00", PublicationStatus.PUBLISHED, true),
                course(2L, "MEE 101", "3.00", 1, 1, 2024, RepeatStatus.REGULAR, "F", "0.00", PublicationStatus.PUBLISHED, true),
                course(3L, "CSE 201", "3.00", 2, 1, 2025, RepeatStatus.REGULAR, null, null, PublicationStatus.UNPUBLISHED, true),
                course(4L, "CSE 203", "3.00", 2, 1, 2025, RepeatStatus.REGULAR, "", null, PublicationStatus.PUBLISHED, true)
        );

        OverallAcademicSummary summary = engine.calculateOverall(courses, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        // Included: CSE 101 (12.00) + MEE 101 F (0.00) = 12.00 / 6.00 = 2.00
        assertThat(summary.overallCgpa()).isEqualByComparingTo("2.00");
        assertThat(summary.totalIncludedCredits()).isEqualByComparingTo("6.00");
        assertThat(summary.totalRegisteredCredits()).isEqualByComparingTo("12.00");
        assertThat(summary.totalFailedCredits()).isEqualByComparingTo("3.00");
        assertThat(summary.semesterSummaries().get(1).sgpa()).isNull();
    }

    @Test
    void rejectsInvalidZeroOrNegativeCredits() {
        List<CalculableCourse> invalid = List.of(
                course(1L, "CSE 101", "0.00", 1, 1, 2024, RepeatStatus.REGULAR, "A", "3.75", PublicationStatus.PUBLISHED, true)
        );

        assertThatThrownBy(() -> engine.calculateOverall(invalid, RepeatPolicyType.COUNT_ALL_ATTEMPTS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid credit");
    }

    @Test
    void evaluatesAllFourRepeatCoursePoliciesCorrectly() {
        // MEE 101: 2024 D (2.00), 2025 B+ (3.25), 2026 C (2.25)
        List<CalculableCourse> attempts = List.of(
                course(1L, "MEE 101", "3.00", 1, 1, 2024, RepeatStatus.RE_ENROLLED, "D", "2.00", PublicationStatus.PUBLISHED, true),
                course(2L, "MEE 101", "3.00", 1, 1, 2025, RepeatStatus.REPEAT, "B+", "3.25", PublicationStatus.PUBLISHED, false),
                course(3L, "MEE 101", "3.00", 1, 1, 2026, RepeatStatus.REPEAT, "C", "2.25", PublicationStatus.PUBLISHED, false)
        );

        // 1. Count all attempts: (6.00 + 9.75 + 6.75) / 9 = 22.50 / 9 = 2.50
        OverallAcademicSummary countAll = engine.calculateOverall(attempts, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(countAll.overallCgpa()).isEqualByComparingTo("2.50");
        assertThat(countAll.totalIncludedCredits()).isEqualByComparingTo("9.00");

        // 2. Replace with latest attempt (2026 C = 2.25)
        OverallAcademicSummary latest = engine.calculateOverall(attempts, RepeatPolicyType.REPLACE_WITH_LATEST);
        assertThat(latest.overallCgpa()).isEqualByComparingTo("2.25");
        assertThat(latest.totalIncludedCredits()).isEqualByComparingTo("3.00");

        // 3. Keep best grade (2025 B+ = 3.25)
        OverallAcademicSummary best = engine.calculateOverall(attempts, RepeatPolicyType.KEEP_BEST_GRADE);
        assertThat(best.overallCgpa()).isEqualByComparingTo("3.25");
        assertThat(best.totalIncludedCredits()).isEqualByComparingTo("3.00");

        // 4. Manual selection (only courseId=1 manuallyIncludedInCgpa=true -> D = 2.00)
        OverallAcademicSummary manual = engine.calculateOverall(attempts, RepeatPolicyType.MANUAL_SELECTION);
        assertThat(manual.overallCgpa()).isEqualByComparingTo("2.00");
        assertThat(manual.totalIncludedCredits()).isEqualByComparingTo("3.00");
    }

    @Test
    void calculatesRealMyInfoFixtureResultsAccurately() throws IOException {
        String html = new ClassPathResource("fixtures/Myinfo-HSTU_6ea53841.html")
                .getContentAsString(StandardCharsets.UTF_8);
        ImportPreviewDto preview = parser.parse(html, hstuGrades);

        List<CalculableCourse> courses = new ArrayList<>();
        long syntheticId = 1L;
        for (ParsedSemesterDto sem : preview.getSemesters()) {
            for (ParsedCourseDto c : sem.getCourses()) {
                courses.add(new CalculableCourse(
                        syntheticId++,
                        c.getCourseCode(),
                        c.getCourseName(),
                        c.getCredit(),
                        sem.getLevelNumber(),
                        sem.getSemesterNumber(),
                        sem.getAcademicYear(),
                        c.getRepeatStatus(),
                        c.getLetterGrade(),
                        c.getGradePoint(),
                        c.getPublicationStatus(),
                        true
                ));
            }
        }

        // Null policy -> policyExplicitlySelected=false with official warning preserved
        OverallAcademicSummary summary = engine.calculateOverall(courses, null);
        assertThat(summary.policyExplicitlySelected()).isFalse();
        assertThat(summary.policyWarningMessage())
                .isEqualTo("Repeat course calculation policy is not yet verified against the official HSTU curriculum.");
        assertThat(summary.completedSemestersCount()).isEqualTo(2);
        assertThat(summary.remainingSemestersCount()).isEqualTo(6);
        assertThat(summary.totalIncludedCredits()).isEqualByComparingTo("38.25");
        assertThat(summary.totalRegisteredCredits()).isEqualByComparingTo("62.75");
        assertThat(summary.totalQualityPoints()).isEqualByComparingTo("115.50");
        assertThat(summary.overallCgpa()).isEqualByComparingTo("3.02");

        // Chronological order: 2024 L1S1 (2.97), 2024 L1S2 (3.06), 2025 L2S1 (null), 2026 L1S1 (null)
        assertThat(summary.semesterSummaries()).hasSize(4);
        assertThat(summary.semesterSummaries().get(0).sgpa()).isEqualByComparingTo("2.97");
        assertThat(summary.semesterSummaries().get(1).sgpa()).isEqualByComparingTo("3.06");
        assertThat(summary.semesterSummaries().get(2).sgpa()).isNull();
        assertThat(summary.semesterSummaries().get(3).sgpa()).isNull();
    }

    @Test
    void calculatesTargetCgpaMaxPossibleAndImpossibleScenarios() {
        // Prompt example: Current CGPA 3.20, Completed 60 credits (QP = 192.00), Remaining 60 credits, Target 3.50
        TargetCgpaProjection achievable = engine.calculateTargetProjection(
                new BigDecimal("60.00"),
                new BigDecimal("192.00"),
                new BigDecimal("60.00"),
                new BigDecimal("3.50"),
                new BigDecimal("4.00")
        );
        assertThat(achievable.achievable()).isTrue();
        assertThat(achievable.requiredFutureGpa()).isEqualByComparingTo("3.80");
        assertThat(achievable.maxPossibleCgpa()).isEqualByComparingTo("3.60");
        assertThat(achievable.scenarios()).isNotEmpty();

        // Impossible target: 3.70 exceeds maxPossibleCgpa 3.60 (requires 4.20)
        TargetCgpaProjection impossible = engine.calculateTargetProjection(
                new BigDecimal("60.00"),
                new BigDecimal("192.00"),
                new BigDecimal("60.00"),
                new BigDecimal("3.70"),
                new BigDecimal("4.00")
        );
        assertThat(impossible.achievable()).isFalse();
        assertThat(impossible.requiredFutureGpa()).isEqualByComparingTo("4.20");
        assertThat(impossible.maxPossibleCgpa()).isEqualByComparingTo("3.60");
        assertThat(impossible.explanation()).contains("exceeds the maximum 4.00 scale");
    }

    @Test
    void simulatesWhatIfGradeChangesWithoutMutatingOriginalRecords() {
        List<CalculableCourse> actual = List.of(
                course(10L, "MEE 101", "3.00", 1, 1, 2024, RepeatStatus.RE_ENROLLED, "D", "2.00", PublicationStatus.PUBLISHED, true),
                course(11L, "CSE 101", "3.00", 1, 1, 2024, RepeatStatus.REGULAR, "B+", "3.25", PublicationStatus.PUBLISHED, true)
        );

        OverallAcademicSummary before = engine.calculateOverall(actual, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(before.overallCgpa()).isEqualByComparingTo("2.63");

        OverallAcademicSummary simulated = engine.simulateWhatIf(
                actual,
                Map.of(10L, new SimulatedGradeChange(10L, "A+", new BigDecimal("4.00"))),
                RepeatPolicyType.COUNT_ALL_ATTEMPTS
        );
        assertThat(simulated.overallCgpa()).isEqualByComparingTo("3.63");

        // Original course list remains untouched
        assertThat(actual.get(0).letterGrade()).isEqualTo("D");
        assertThat(engine.calculateOverall(actual, RepeatPolicyType.COUNT_ALL_ATTEMPTS).overallCgpa())
                .isEqualByComparingTo("2.63");
    }

    @Test
    void enforcesFiftyPercentCreditPassPromotionRule() {
        // Exactly 10.00 / 20.00 passed = 50.0% -> Promoted to Level 1 Semester II
        List<CalculableCourse> exactFifty = List.of(
                course(1L, "CSE 101", "10.00", 1, 1, 2024, RepeatStatus.REGULAR, "B", "3.00", PublicationStatus.PUBLISHED, true),
                course(2L, "CSE 103", "10.00", 1, 1, 2024, RepeatStatus.REGULAR, "F", "0.00", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary promotedSum = engine.calculateOverall(exactFifty, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(promotedSum.standingPromoted()).isTrue();
        assertThat(promotedSum.promotionStandingText()).isEqualTo("Promoted to Level 1 Semester II");
        assertThat(promotedSum.promotionStandingDetail()).isEqualTo("Congratulations!");
        assertThat(promotedSum.semesterSummaries().get(0).passPercentage()).isEqualByComparingTo("50.0");

        // 9.25 / 19.00 passed = 48.7% < 50% -> Stay in Level 1 Semester I
        List<CalculableCourse> belowFifty = List.of(
                course(3L, "CSE 101", "9.25", 1, 1, 2024, RepeatStatus.REGULAR, "A", "3.75", PublicationStatus.PUBLISHED, true),
                course(4L, "CSE 103", "9.75", 1, 1, 2024, RepeatStatus.REGULAR, "F", "0.00", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary retainedSum = engine.calculateOverall(belowFifty, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(retainedSum.standingPromoted()).isFalse();
        assertThat(retainedSum.promotionStandingText()).isEqualTo("Stay in Level 1 Semester I");
        assertThat(retainedSum.promotionStandingDetail()).contains("50% Credit Pass Rule");
        assertThat(retainedSum.currentAcademicLevel()).isEqualTo(1);
        assertThat(retainedSum.currentStanding()).isEqualTo("Level 1, Semester I");
        assertThat(retainedSum.graduationStatus()).isNull();
    }

    @Test
    void detectsCurrentSemesterUndergraduateGraduateAndMastersGraduate() {
        // Active student promoted from L1S2 -> Level 2, Semester I
        List<CalculableCourse> activeUg = List.of(
                course(1L, "CSE 101", "19.00", 1, 1, 2024, RepeatStatus.REGULAR, "A", "3.75", PublicationStatus.PUBLISHED, true),
                course(2L, "CSE 151", "19.00", 1, 2, 2024, RepeatStatus.REGULAR, "B+", "3.25", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary activeSum = engine.calculateOverall(activeUg, RepeatPolicyType.COUNT_ALL_ATTEMPTS, "B.Sc. in CSE");
        assertThat(activeSum.currentStanding()).isEqualTo("Level 2, Semester I");
        assertThat(activeSum.graduationStatus()).isNull();

        // Undergraduate Graduate: L4S2 promoted -> Graduate
        List<CalculableCourse> ugGrad = List.of(
                course(3L, "CSE 451", "20.00", 4, 2, 2027, RepeatStatus.REGULAR, "A", "3.75", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary ugGradSum = engine.calculateOverall(ugGrad, RepeatPolicyType.COUNT_ALL_ATTEMPTS, "B.Sc. in CSE");
        assertThat(ugGradSum.currentStanding()).isEqualTo("Graduate");
        assertThat(ugGradSum.graduationStatus()).isEqualTo("GRADUATE");

        // Master's Graduate: M.Sc. L2S2 promoted -> Master's Graduate
        List<CalculableCourse> msGrad = List.of(
                course(4L, "CSE 551", "18.00", 2, 2, 2028, RepeatStatus.REGULAR, "A+", "4.00", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary msGradSum = engine.calculateOverall(msGrad, RepeatPolicyType.COUNT_ALL_ATTEMPTS, "M.Sc. in Computer Science and Engineering");
        assertThat(msGradSum.currentStanding()).isEqualTo("Master's Graduate");
        assertThat(msGradSum.graduationStatus()).isEqualTo("MASTERS_GRADUATE");

        // Level 5 Semester II promoted -> Master's Graduate
        List<CalculableCourse> lvl5Grad = List.of(
                course(5L, "CSE 551", "18.00", 5, 2, 2028, RepeatStatus.REGULAR, "A", "3.75", PublicationStatus.PUBLISHED, true)
        );
        OverallAcademicSummary lvl5Sum = engine.calculateOverall(lvl5Grad, RepeatPolicyType.COUNT_ALL_ATTEMPTS, "Computer Science and Engineering");
        assertThat(lvl5Sum.currentStanding()).isEqualTo("Master's Graduate");
        assertThat(lvl5Sum.graduationStatus()).isEqualTo("MASTERS_GRADUATE");
    }

    @Test
    void evaluatesAllImprovementAndRepeatExamScenarios() {
        // Eligible Improvement (< 2.75): Original C (2.25), Improvement A (3.75) -> Effective A (Improved)
        CourseExamResolution s1 = CourseExamResolution.resolve("C", new BigDecimal("2.25"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "A", new BigDecimal("3.75"));
        assertThat(s1.effectiveLetterGrade()).isEqualTo("A");
        assertThat(s1.effectiveGradePoint()).isEqualByComparingTo("3.75");
        assertThat(s1.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.IMPROVED);

        // Eligible Improvement (< 2.75): Original C+ (2.50), Improvement D (2.00) -> Effective C+ (Original Retained)
        CourseExamResolution s2 = CourseExamResolution.resolve("C+", new BigDecimal("2.50"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "D", new BigDecimal("2.00"));
        assertThat(s2.effectiveLetterGrade()).isEqualTo("C+");
        assertThat(s2.effectiveGradePoint()).isEqualByComparingTo("2.50");
        assertThat(s2.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.ORIGINAL_RETAINED);

        // Eligible Improvement (< 2.75): Original C+ (2.50), Improvement F (0.00) -> Effective C+ (Original Retained)
        CourseExamResolution s3 = CourseExamResolution.resolve("C+", new BigDecimal("2.50"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "F", new BigDecimal("0.00"));
        assertThat(s3.effectiveLetterGrade()).isEqualTo("C+");
        assertThat(s3.effectiveGradePoint()).isEqualByComparingTo("2.50");
        assertThat(s3.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.ORIGINAL_RETAINED);

        // Ineligible Improvement (>= 2.75): Original B- (2.75) or B (3.00) retains Original
        CourseExamResolution ineligibleHigh = CourseExamResolution.resolve("B-", new BigDecimal("2.75"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "A+", new BigDecimal("4.00"));
        assertThat(ineligibleHigh.effectiveLetterGrade()).isEqualTo("B-");
        assertThat(ineligibleHigh.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.ORIGINAL_RETAINED);

        // Ineligible Improvement (F): F is Repeat-only, not Improvement
        CourseExamResolution ineligibleFail = CourseExamResolution.resolve("F", new BigDecimal("0.00"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "B", new BigDecimal("3.00"));
        assertThat(ineligibleFail.effectiveLetterGrade()).isEqualTo("F");
        assertThat(ineligibleFail.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.FAILED);

        // Repeat (F only): Original F (0.00), Repeat A (3.75) -> Effective A (Passed)
        CourseExamResolution s5 = CourseExamResolution.resolve("F", new BigDecimal("0.00"), com.hstu.smartcgpa.model.ExamType.REPEAT, "A", new BigDecimal("3.75"));
        assertThat(s5.effectiveLetterGrade()).isEqualTo("A");
        assertThat(s5.effectiveGradePoint()).isEqualByComparingTo("3.75");
        assertThat(s5.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.PASSED);

        // Repeat (F only): Original F (0.00), Repeat F (0.00) -> Effective F (Failed)
        CourseExamResolution s6 = CourseExamResolution.resolve("F", new BigDecimal("0.00"), com.hstu.smartcgpa.model.ExamType.REPEAT, "F", new BigDecimal("0.00"));
        assertThat(s6.effectiveLetterGrade()).isEqualTo("F");
        assertThat(s6.effectiveGradePoint()).isEqualByComparingTo("0.00");
        assertThat(s6.resultStatus()).isEqualTo(com.hstu.smartcgpa.model.ExamResultStatus.FAILED);

        // CGPA & Failed Credits integration: 6 courses of 3.00 credits each = 18.00 credits (no duplicate counting)
        // Effective GPs: 3.75 (C->Imp A) + 2.50 (C+->Imp D) + 2.50 (C+->Imp F) + 2.75 (B- regular) + 3.75 (F->Rep A) + 0.00 (F->Rep F) = 15.25 / 6 = 2.54
        List<CalculableCourse> allSix = List.of(
                new CalculableCourse(1L, "CSE 101", "C1", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REGULAR, "A", new BigDecimal("3.75"), PublicationStatus.PUBLISHED, true, "C", new BigDecimal("2.25"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "A", new BigDecimal("3.75")),
                new CalculableCourse(2L, "CSE 102", "C2", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REGULAR, "C+", new BigDecimal("2.50"), PublicationStatus.PUBLISHED, true, "C+", new BigDecimal("2.50"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "D", new BigDecimal("2.00")),
                new CalculableCourse(3L, "CSE 103", "C3", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REGULAR, "C+", new BigDecimal("2.50"), PublicationStatus.PUBLISHED, true, "C+", new BigDecimal("2.50"), com.hstu.smartcgpa.model.ExamType.IMPROVEMENT, "F", new BigDecimal("0.00")),
                new CalculableCourse(4L, "CSE 104", "C4", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REGULAR, "B-", new BigDecimal("2.75"), PublicationStatus.PUBLISHED, true, "B-", new BigDecimal("2.75"), com.hstu.smartcgpa.model.ExamType.REGULAR, null, null),
                new CalculableCourse(5L, "CSE 105", "C5", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REPEAT, "A", new BigDecimal("3.75"), PublicationStatus.PUBLISHED, true, "F", new BigDecimal("0.00"), com.hstu.smartcgpa.model.ExamType.REPEAT, "A", new BigDecimal("3.75")),
                new CalculableCourse(6L, "CSE 106", "C6", new BigDecimal("3.00"), 1, 1, 2024, RepeatStatus.REPEAT, "F", new BigDecimal("0.00"), PublicationStatus.PUBLISHED, true, "F", new BigDecimal("0.00"), com.hstu.smartcgpa.model.ExamType.REPEAT, "F", new BigDecimal("0.00"))
        );

        OverallAcademicSummary summary = engine.calculateOverall(allSix, RepeatPolicyType.COUNT_ALL_ATTEMPTS);
        assertThat(summary.totalIncludedCredits()).isEqualByComparingTo("18.00");
        assertThat(summary.totalFailedCredits()).isEqualByComparingTo("3.00");
        assertThat(summary.overallCgpa()).isEqualByComparingTo("2.54");
    }

    private CalculableCourse course(
            Long id,
            String code,
            String credit,
            int level,
            int semester,
            int year,
            RepeatStatus repeatStatus,
            String lg,
            String gp,
            PublicationStatus pub,
            boolean manualInclude
    ) {
        return new CalculableCourse(
                id,
                code,
                code + " Course",
                new BigDecimal(credit),
                level,
                semester,
                year,
                repeatStatus,
                lg,
                gp != null ? new BigDecimal(gp) : null,
                pub,
                manualInclude
        );
    }
}
