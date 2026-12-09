package com.hstu.smartcgpa.calculator;

import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class CgpaCalculatorEngine {

    private static final BigDecimal DEFAULT_MAX_GRADE_POINT = new BigDecimal("4.00");
    private static final BigDecimal ZERO_2 = new BigDecimal("0.00");
    private static final int TOTAL_UNDERGRADUATE_SEMESTERS = 8;

    private static final Comparator<IndexedCourse> CHRONOLOGICAL_ORDER = Comparator
            .comparing((IndexedCourse ic) -> ic.course().academicYear(), Comparator.nullsLast(Integer::compareTo))
            .thenComparing(ic -> ic.course().levelNumber(), Comparator.nullsLast(Integer::compareTo))
            .thenComparing(ic -> ic.course().semesterNumber(), Comparator.nullsLast(Integer::compareTo))
            .thenComparing(ic -> ic.course().courseId(), Comparator.nullsLast(Long::compareTo))
            .thenComparingInt(IndexedCourse::index);

    public OverallAcademicSummary calculateOverall(
            List<CalculableCourse> courses,
            RepeatPolicyType configuredPolicy
    ) {
        return calculateOverall(courses, configuredPolicy, "");
    }

    public OverallAcademicSummary calculateOverall(
            List<CalculableCourse> courses,
            RepeatPolicyType configuredPolicy,
            String programHints
    ) {
        if (courses == null || courses.isEmpty()) {
            return new OverallAcademicSummary(
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    0,
                    TOTAL_UNDERGRADUATE_SEMESTERS,
                    1,
                    "Level 1, Semester I",
                    "Level 1, Sem I",
                    null,
                    null,
                    null,
                    null,
                    "No Graded Results Yet",
                    "Import published semester results to view progression status.",
                    configuredPolicy != null ? configuredPolicy : RepeatPolicyType.COUNT_ALL_ATTEMPTS,
                    configuredPolicy != null,
                    RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE,
                    List.of()
            );
        }

        for (CalculableCourse c : courses) {
            if (c.credit() == null || c.credit().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "Invalid credit value for course " + c.courseCode() + ": credit must be greater than zero."
                );
            }
        }

        boolean policyExplicit = configuredPolicy != null;
        RepeatPolicyType effectivePolicy = policyExplicit ? configuredPolicy : RepeatPolicyType.COUNT_ALL_ATTEMPTS;

        List<IndexedCourse> indexed = new ArrayList<>(courses.size());
        for (int i = 0; i < courses.size(); i++) {
            indexed.add(new IndexedCourse(i, courses.get(i)));
        }
        indexed.sort(CHRONOLOGICAL_ORDER);

        Map<Integer, InclusionDecision> decisions = evaluateRepeatInclusion(indexed, effectivePolicy);

        // Group chronologically by (academicYear, levelNumber, semesterNumber)
        Map<SemesterKey, List<IndexedCourse>> semesterBuckets = new LinkedHashMap<>();
        int highestLevel = 1;
        for (IndexedCourse ic : indexed) {
            CalculableCourse c = ic.course();
            if (c.levelNumber() != null && c.levelNumber() > highestLevel) {
                highestLevel = c.levelNumber();
            }
            SemesterKey key = new SemesterKey(c.academicYear(), c.levelNumber(), c.semesterNumber());
            semesterBuckets.computeIfAbsent(key, k -> new ArrayList<>()).add(ic);
        }

        BigDecimal cumulativeIncludedCredits = BigDecimal.ZERO;
        BigDecimal cumulativeIncludedQp = BigDecimal.ZERO;
        BigDecimal totalRegisteredCredits = BigDecimal.ZERO;
        BigDecimal totalFailedCredits = BigDecimal.ZERO;

        List<SemesterCalculationSummary> semesterSummaries = new ArrayList<>();
        Map<String, Boolean> completedDistinctSlots = new HashMap<>();
        BigDecimal latestSemesterGpa = null;
        BigDecimal bestSemesterGpa = null;

        for (Map.Entry<SemesterKey, List<IndexedCourse>> entry : semesterBuckets.entrySet()) {
            SemesterKey key = entry.getKey();
            List<IndexedCourse> bucket = entry.getValue();

            BigDecimal semGradedCredits = BigDecimal.ZERO;
            BigDecimal semRegisteredCredits = BigDecimal.ZERO;
            BigDecimal semPassedCredits = BigDecimal.ZERO;
            BigDecimal semQualityPoints = BigDecimal.ZERO;
            int publishedGradedCount = 0;
            int unpublishedCount = 0;
            int failedCount = 0;
            List<CourseEvaluationResult> evals = new ArrayList<>(bucket.size());

            for (IndexedCourse ic : bucket) {
                CalculableCourse c = ic.course();
                CourseExamResolution examRes = c.resolveExam();
                BigDecimal effectiveGp = examRes.effectiveGradePoint();
                semRegisteredCredits = semRegisteredCredits.add(c.credit());
                totalRegisteredCredits = totalRegisteredCredits.add(c.credit());

                if (c.isPublishedAndGraded()) {
                    publishedGradedCount++;

                    if (effectiveGp.compareTo(BigDecimal.ZERO) > 0) {
                        // HSTU rule: only passed courses contribute to semester SGPA.
                        BigDecimal qp = c.credit().multiply(effectiveGp);
                        semGradedCredits = semGradedCredits.add(c.credit());
                        semQualityPoints = semQualityPoints.add(qp);
                        semPassedCredits = semPassedCredits.add(c.credit());
                    } else {
                        // Failed courses are tracked, but their credits and points are excluded from SGPA.
                        failedCount++;
                    }
                } else {
                    unpublishedCount++;
                }

                InclusionDecision decision = decisions.get(ic.index());
                BigDecimal includedQp = decision.included() && effectiveGp != null
                        ? c.credit().multiply(effectiveGp)
                        : ZERO_2;

                if (effectiveGp != null && effectiveGp.compareTo(BigDecimal.ZERO) == 0
                        && c.isPublishedAndGraded()) {
                    // Failed courses are tracked for academic standing, but HSTU CGPA
                    // excludes both their grade points and credits until a passing attempt exists.
                    totalFailedCredits = totalFailedCredits.add(c.credit());
                }

                if (decision.included()) {
                    cumulativeIncludedCredits = cumulativeIncludedCredits.add(c.credit());
                    cumulativeIncludedQp = cumulativeIncludedQp.add(includedQp);
                }

                evals.add(new CourseEvaluationResult(
                        c,
                        decision.included(),
                        decision.reason(),
                        includedQp.setScale(2, RoundingMode.HALF_UP),
                        examRes.originalLetterGrade(),
                        examRes.reExamLetterGrade(),
                        examRes.effectiveLetterGrade(),
                        effectiveGp,
                        examRes.examType(),
                        examRes.resultStatus()
                ));
            }

            BigDecimal sgpa = semGradedCredits.compareTo(BigDecimal.ZERO) > 0
                    ? semQualityPoints.divide(semGradedCredits, 2, RoundingMode.HALF_UP)
                    : null;

            BigDecimal cumulativeAfter = cumulativeIncludedCredits.compareTo(BigDecimal.ZERO) > 0
                    ? cumulativeIncludedQp.divide(cumulativeIncludedCredits, 2, RoundingMode.HALF_UP)
                    : null;

            PublicationStatus semStatus = publishedGradedCount > 0
                    ? PublicationStatus.PUBLISHED
                    : PublicationStatus.UNPUBLISHED;

            boolean hasGraded = semGradedCredits.compareTo(BigDecimal.ZERO) > 0
                    && semRegisteredCredits.compareTo(BigDecimal.ZERO) > 0;
            BigDecimal passPercentage = hasGraded
                    ? semPassedCredits.multiply(new BigDecimal("100"))
                        .divide(semRegisteredCredits, 1, RoundingMode.HALF_UP)
                    : null;
            Boolean promoted = hasGraded
                    ? semPassedCredits.multiply(new BigDecimal("100"))
                        .compareTo(semRegisteredCredits.multiply(new BigDecimal("50"))) >= 0
                    : null;
            int curLvl = key.levelNumber() != null ? key.levelNumber() : 1;
            int curSem = key.semesterNumber() != null ? key.semesterNumber() : 1;
            String sameSlotLabel = formatSlotLabel(curLvl, curSem);
            int nextLvl = curSem == 2 ? curLvl + 1 : curLvl;
            int nextSem = curSem == 2 ? 1 : 2;
            String nextSlotLabel = curLvl >= 4 && curSem == 2
                    ? "Program Completion"
                    : formatSlotLabel(nextLvl, nextSem);
            String promotionStatus = "Result Pending";
            if (Boolean.TRUE.equals(promoted)) {
                promotionStatus = "Congratulations! Promoted to " + nextSlotLabel;
            } else if (Boolean.FALSE.equals(promoted)) {
                promotionStatus = "Stay in " + sameSlotLabel + " (< 50% Passed)";
            }

            if (sgpa != null) {
                latestSemesterGpa = sgpa;
                if (bestSemesterGpa == null || sgpa.compareTo(bestSemesterGpa) > 0) {
                    bestSemesterGpa = sgpa;
                }
                if (!Boolean.FALSE.equals(promoted)) {
                    completedDistinctSlots.put(key.levelNumber() + "-" + key.semesterNumber(), Boolean.TRUE);
                }
            }

            String roman = (key.semesterNumber() != null && key.semesterNumber() == 2) ? "II" : "I";
            String label = "Level " + key.levelNumber() + " Semester " + roman + " (" + key.academicYear() + ")";

            semesterSummaries.add(new SemesterCalculationSummary(
                    key.levelNumber(),
                    key.semesterNumber(),
                    key.academicYear(),
                    label,
                    semStatus,
                    sgpa,
                    cumulativeAfter,
                    semGradedCredits.setScale(2, RoundingMode.HALF_UP),
                    semRegisteredCredits.setScale(2, RoundingMode.HALF_UP),
                    semPassedCredits.setScale(2, RoundingMode.HALF_UP),
                    passPercentage,
                    promoted,
                    promotionStatus,
                    semQualityPoints.setScale(2, RoundingMode.HALF_UP),
                    bucket.size(),
                    publishedGradedCount,
                    unpublishedCount,
                    failedCount,
                    evals
            ));
        }

        BigDecimal overallCgpa = cumulativeIncludedCredits.compareTo(BigDecimal.ZERO) > 0
                ? cumulativeIncludedQp.divide(cumulativeIncludedCredits, 2, RoundingMode.HALF_UP)
                : ZERO_2;

        int completedSemesters = Math.min(TOTAL_UNDERGRADUATE_SEMESTERS, completedDistinctSlots.size());
        int remainingSemesters = Math.max(0, TOTAL_UNDERGRADUATE_SEMESTERS - completedSemesters);

        String hints = programHints != null ? programHints.toLowerCase() : "";
        boolean isMastersProgram = hints.matches(".*\\b(m\\.s\\.c?|msc|m\\.b\\.a|mba|m\\.s\\.s|m\\.a|master'?s?|masters|postgraduate|mphil|m\\.phil)\\b.*");
        boolean isFiveYearUg = hints.matches(".*\\b(b\\.arch|barch|d\\.v\\.m|dvm|doctor of veterinary)\\b.*");
        boolean hasLevel5Or6 = semesterSummaries.stream()
                .anyMatch(s -> s.levelNumber() != null && s.levelNumber() >= 5);

        Boolean standingPromoted = null;
        String standingText = "No Graded Results Yet";
        String standingDetail = "Import published semester results to view progression status.";
        int standingLevel = highestLevel;
        String graduationStatus = null;
        String currentStanding = "Level 1, Semester I";
        String currentStandingShort = "Level 1, Sem I";

        SemesterCalculationSummary lastGraded = null;
        for (SemesterCalculationSummary s : semesterSummaries) {
            if (s.promoted() != null) {
                lastGraded = s;
            }
        }
        if (lastGraded == null && !semesterSummaries.isEmpty()) {
            SemesterCalculationSummary latestSlot = semesterSummaries.stream()
                    .max(Comparator
                            .comparing((SemesterCalculationSummary s) -> s.levelNumber() != null ? s.levelNumber() : 1)
                            .thenComparing(s -> s.semesterNumber() != null ? s.semesterNumber() : 1))
                    .orElse(semesterSummaries.get(semesterSummaries.size() - 1));
            int lLvl = latestSlot.levelNumber() != null ? latestSlot.levelNumber() : 1;
            int lSem = latestSlot.semesterNumber() != null ? latestSlot.semesterNumber() : 1;
            String r = lSem == 2 ? "II" : "I";
            standingLevel = lLvl;
            currentStanding = "Level " + lLvl + ", Semester " + r;
            currentStandingShort = "Level " + lLvl + ", Sem " + r;
        } else if (lastGraded != null) {
            int lLvl = lastGraded.levelNumber() != null ? lastGraded.levelNumber() : 1;
            int lSem = lastGraded.semesterNumber() != null ? lastGraded.semesterNumber() : 1;
            int nLvl = lSem == 2 ? lLvl + 1 : lLvl;
            int nSem = lSem == 2 ? 1 : 2;
            String nextLabel = formatSlotLabel(nLvl, nSem);
            String sameLabel = formatSlotLabel(lLvl, lSem);
            boolean ungradedHigher = semesterSummaries.stream()
                    .anyMatch(s -> s.promoted() == null && s.levelNumber() != null && s.levelNumber() > lLvl);

            if (Boolean.TRUE.equals(lastGraded.promoted())) {
                standingPromoted = Boolean.TRUE;
                standingDetail = "Congratulations!";
                boolean isMastersGrad = (isMastersProgram && !isFiveYearUg && lLvl >= 2 && lSem == 2 && !ungradedHigher)
                        || (!isFiveYearUg && lLvl >= 5 && lSem == 2 && !ungradedHigher);
                boolean isUgGrad = !isMastersProgram && !hasLevel5Or6 && !ungradedHigher
                        && ((isFiveYearUg && lLvl >= 5 && lSem == 2) || (!isFiveYearUg && lLvl == 4 && lSem == 2));

                if (isMastersGrad) {
                    graduationStatus = "MASTERS_GRADUATE";
                    standingLevel = lLvl;
                    standingText = "Master's Graduate";
                    currentStanding = "Master's Graduate";
                    currentStandingShort = "Master's Graduate";
                } else if (isUgGrad) {
                    graduationStatus = "GRADUATE";
                    standingLevel = lLvl;
                    standingText = "Graduate";
                    currentStanding = "Graduate";
                    currentStandingShort = "Graduate";
                } else {
                    standingText = "Promoted to " + nextLabel;
                    standingLevel = nLvl;
                    String nextR = nSem == 2 ? "II" : "I";
                    currentStanding = "Level " + nLvl + ", Semester " + nextR;
                    currentStandingShort = "Level " + nLvl + ", Sem " + nextR;
                }
            } else {
                standingPromoted = Boolean.FALSE;
                standingText = "Stay in " + sameLabel;
                standingDetail = "50% Credit Pass Rule: Passed " + lastGraded.passedCredits() + " / " + lastGraded.registeredCredits()
                        + " credits (" + lastGraded.passPercentage() + "% < 50% required) in " + lastGraded.displayLabel()
                        + ". Student remains in the same semester.";
                standingLevel = lLvl;
                String curR = lSem == 2 ? "II" : "I";
                currentStanding = "Level " + lLvl + ", Semester " + curR;
                currentStandingShort = "Level " + lLvl + ", Sem " + curR;
            }
        }

        return new OverallAcademicSummary(
                overallCgpa,
                cumulativeIncludedQp.setScale(2, RoundingMode.HALF_UP),
                cumulativeIncludedCredits.setScale(2, RoundingMode.HALF_UP),
                totalRegisteredCredits.setScale(2, RoundingMode.HALF_UP),
                totalFailedCredits.setScale(2, RoundingMode.HALF_UP),
                completedSemesters,
                remainingSemesters,
                standingLevel,
                currentStanding,
                currentStandingShort,
                graduationStatus,
                latestSemesterGpa,
                bestSemesterGpa,
                standingPromoted,
                standingText,
                standingDetail,
                effectivePolicy,
                policyExplicit,
                RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE,
                semesterSummaries
        );
    }

    public TargetCgpaProjection calculateTargetProjection(
            BigDecimal currentCompletedCredits,
            BigDecimal currentQualityPoints,
            BigDecimal remainingCredits,
            BigDecimal targetCgpa,
            BigDecimal maxScalePoint
    ) {
        BigDecimal completed = currentCompletedCredits != null ? currentCompletedCredits : BigDecimal.ZERO;
        BigDecimal qualityPoints = currentQualityPoints != null ? currentQualityPoints : BigDecimal.ZERO;
        BigDecimal remaining = remainingCredits != null ? remainingCredits : BigDecimal.ZERO;
        BigDecimal target = targetCgpa != null ? targetCgpa : BigDecimal.ZERO;
        BigDecimal maxPoint = (maxScalePoint != null && maxScalePoint.compareTo(BigDecimal.ZERO) > 0)
                ? maxScalePoint
                : DEFAULT_MAX_GRADE_POINT;

        BigDecimal currentCgpa = completed.compareTo(BigDecimal.ZERO) > 0
                ? qualityPoints.divide(completed, 2, RoundingMode.HALF_UP)
                : ZERO_2;
        BigDecimal finalTotalCredits = completed.add(remaining);

        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            boolean alreadyMet = currentCgpa.compareTo(target) >= 0;
            return new TargetCgpaProjection(
                    completed.setScale(2, RoundingMode.HALF_UP),
                    qualityPoints.setScale(2, RoundingMode.HALF_UP),
                    currentCgpa,
                    ZERO_2,
                    target.setScale(2, RoundingMode.HALF_UP),
                    finalTotalCredits.setScale(2, RoundingMode.HALF_UP),
                    ZERO_2,
                    currentCgpa,
                    alreadyMet,
                    alreadyMet
                            ? "Target CGPA is already achieved with zero remaining credits."
                            : "Target CGPA cannot be reached because remaining credits are 0.00.",
                    List.of()
            );
        }

        BigDecimal maxTotalQp = qualityPoints.add(remaining.multiply(maxPoint));
        BigDecimal maxPossibleCgpa = maxTotalQp.divide(finalTotalCredits, 2, RoundingMode.HALF_UP);

        BigDecimal requiredTotalQp = target.multiply(finalTotalCredits);
        BigDecimal requiredRemainingQp = requiredTotalQp.subtract(qualityPoints);
        BigDecimal requiredFutureGpa = requiredRemainingQp.divide(remaining, 2, RoundingMode.HALF_UP);

        boolean achievable;
        String explanation;

        if (target.compareTo(BigDecimal.ZERO) < 0 || target.compareTo(maxPoint) > 0) {
            achievable = false;
            explanation = "Target CGPA must be between 0.00 and " + maxPoint.setScale(2, RoundingMode.HALF_UP) + ".";
        } else if (requiredFutureGpa.compareTo(maxPoint) > 0) {
            achievable = false;
            explanation = "Target CGPA of " + target.setScale(2, RoundingMode.HALF_UP)
                    + " requires an average future GPA of " + requiredFutureGpa
                    + " across the remaining " + remaining.setScale(2, RoundingMode.HALF_UP)
                    + " credits, which exceeds the maximum " + maxPoint.setScale(2, RoundingMode.HALF_UP)
                    + " scale. Maximum possible CGPA is " + maxPossibleCgpa + ".";
        } else if (requiredFutureGpa.compareTo(BigDecimal.ZERO) <= 0) {
            achievable = true;
            requiredFutureGpa = ZERO_2;
            explanation = "Target CGPA is already secured based on your current quality points.";
        } else {
            achievable = true;
            explanation = "Achievable: you need an average GPA of " + requiredFutureGpa
                    + " across your remaining " + remaining.setScale(2, RoundingMode.HALF_UP) + " credits.";
        }

        List<BigDecimal> scenarioGpas = List.of(
                new BigDecimal("4.00"),
                new BigDecimal("3.75"),
                new BigDecimal("3.50"),
                new BigDecimal("3.25"),
                new BigDecimal("3.00")
        );
        List<FutureGpaScenario> scenarios = new ArrayList<>();
        for (BigDecimal assumed : scenarioGpas) {
            if (assumed.compareTo(maxPoint) <= 0) {
                BigDecimal projectedQp = qualityPoints.add(remaining.multiply(assumed));
                BigDecimal projectedFinal = projectedQp.divide(finalTotalCredits, 2, RoundingMode.HALF_UP);
                scenarios.add(new FutureGpaScenario(assumed, projectedFinal, projectedFinal.compareTo(target) >= 0));
            }
        }

        return new TargetCgpaProjection(
                completed.setScale(2, RoundingMode.HALF_UP),
                qualityPoints.setScale(2, RoundingMode.HALF_UP),
                currentCgpa,
                remaining.setScale(2, RoundingMode.HALF_UP),
                target.setScale(2, RoundingMode.HALF_UP),
                finalTotalCredits.setScale(2, RoundingMode.HALF_UP),
                requiredFutureGpa,
                maxPossibleCgpa,
                achievable,
                explanation,
                scenarios
        );
    }

    public OverallAcademicSummary simulateWhatIf(
            List<CalculableCourse> actualCourses,
            Map<Long, SimulatedGradeChange> simulatedChanges,
            RepeatPolicyType policyType
    ) {
        if (actualCourses == null) {
            return calculateOverall(List.of(), policyType);
        }
        Map<Long, SimulatedGradeChange> changes = simulatedChanges == null ? Map.of() : simulatedChanges;
        List<CalculableCourse> simulated = new ArrayList<>(actualCourses.size());

        for (CalculableCourse course : actualCourses) {
            if (course.courseId() != null && changes.containsKey(course.courseId())) {
                SimulatedGradeChange change = changes.get(course.courseId());
                simulated.add(course.withSimulatedGrade(change.letterGrade(), change.gradePoint()));
            } else {
                simulated.add(course);
            }
        }
        return calculateOverall(simulated, policyType);
    }

    private Map<Integer, InclusionDecision> evaluateRepeatInclusion(
            List<IndexedCourse> sortedChronologically,
            RepeatPolicyType policy
    ) {
        Map<Integer, InclusionDecision> result = new HashMap<>();
        Map<String, List<IndexedCourse>> publishedByCode = new LinkedHashMap<>();

        for (IndexedCourse ic : sortedChronologically) {
            CalculableCourse c = ic.course();
            if (!c.isPublishedAndGraded()) {
                result.put(ic.index(), new InclusionDecision(false, "Unpublished or missing grade"));
            } else if (c.effectiveGradePoint().compareTo(BigDecimal.ZERO) == 0) {
                // HSTU rule: an F attempt contributes neither credits nor quality points
                // to CGPA. A later passing repeat/improvement attempt is evaluated normally.
                result.put(ic.index(), new InclusionDecision(false,
                        "Excluded (Failed course; credit not counted in CGPA)"));
            } else {
                publishedByCode.computeIfAbsent(c.normalizedCourseCode(), k -> new ArrayList<>()).add(ic);
            }
        }

        for (List<IndexedCourse> attempts : publishedByCode.values()) {
            if (attempts.size() == 1) {
                IndexedCourse single = attempts.get(0);
                if (policy == RepeatPolicyType.MANUAL_SELECTION && !single.course().manuallyIncludedInCgpa()) {
                    result.put(single.index(), new InclusionDecision(false, "Excluded manually"));
                } else {
                    result.put(single.index(), new InclusionDecision(true, "Included"));
                }
                continue;
            }

            switch (policy) {
                case COUNT_ALL_ATTEMPTS -> {
                    for (IndexedCourse ic : attempts) {
                        result.put(ic.index(), new InclusionDecision(true, "Included (Count all attempts)"));
                    }
                }
                case REPLACE_WITH_LATEST -> {
                    IndexedCourse latest = attempts.get(attempts.size() - 1);
                    String latestLabel = formatAttemptLabel(latest.course());
                    for (IndexedCourse ic : attempts) {
                        if (ic.index() == latest.index()) {
                            result.put(ic.index(), new InclusionDecision(true, "Included (Latest attempt)"));
                        } else {
                            result.put(ic.index(), new InclusionDecision(false, "Replaced by latest attempt (" + latestLabel + ")"));
                        }
                    }
                }
                case KEEP_BEST_GRADE -> {
                    IndexedCourse best = attempts.get(0);
                    for (IndexedCourse ic : attempts) {
                        int cmp = ic.course().effectiveGradePoint().compareTo(best.course().effectiveGradePoint());
                        if (cmp >= 0) {
                            best = ic;
                        }
                    }
                    String bestLabel = formatAttemptLabel(best.course());
                    for (IndexedCourse ic : attempts) {
                        if (ic.index() == best.index()) {
                            result.put(ic.index(), new InclusionDecision(true, "Included (Best grade)"));
                        } else {
                            result.put(ic.index(), new InclusionDecision(false, "Excluded (Best grade in " + bestLabel + ")"));
                        }
                    }
                }
                case MANUAL_SELECTION -> {
                    for (IndexedCourse ic : attempts) {
                        if (ic.course().manuallyIncludedInCgpa()) {
                            result.put(ic.index(), new InclusionDecision(true, "Included (Manual selection)"));
                        } else {
                            result.put(ic.index(), new InclusionDecision(false, "Excluded manually"));
                        }
                    }
                }
            }
        }

        return result;
    }

    private String formatAttemptLabel(CalculableCourse c) {
        String roman = (c.semesterNumber() != null && c.semesterNumber() == 2) ? "II" : "I";
        return "L" + c.levelNumber() + "S" + roman + " " + c.academicYear();
    }

    private String formatSlotLabel(int levelNumber, int semesterNumber) {
        String roman = semesterNumber == 2 ? "II" : "I";
        return "Level " + levelNumber + " Semester " + roman;
    }

    private record IndexedCourse(int index, CalculableCourse course) {
    }

    private record SemesterKey(Integer academicYear, Integer levelNumber, Integer semesterNumber) {
    }

    private record InclusionDecision(boolean included, String reason) {
    }
}
