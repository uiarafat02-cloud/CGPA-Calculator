package com.hstu.smartcgpa.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hstu.smartcgpa.calculator.CourseExamResolution;
import com.hstu.smartcgpa.calculator.ExamAttemptRecord;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.exception.ResourceNotFoundException;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.ExamType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.CourseRepository;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.SemesterRepository;
import com.hstu.smartcgpa.util.HtmlSanitizerUtils;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SemesterService {

    private final AcademicContextService academicContextService;
    private final SemesterRepository semesterRepository;
    private final CourseRepository courseRepository;
    private final GradeConfigurationRepository gradeConfigurationRepository;
    private final CourseInputValidator courseInputValidator;
    private final ObjectMapper objectMapper;

    public SemesterService(
            AcademicContextService academicContextService,
            SemesterRepository semesterRepository,
            CourseRepository courseRepository,
            GradeConfigurationRepository gradeConfigurationRepository,
            CourseInputValidator courseInputValidator,
            ObjectMapper objectMapper
    ) {
        this.academicContextService = academicContextService;
        this.semesterRepository = semesterRepository;
        this.courseRepository = courseRepository;
        this.gradeConfigurationRepository = gradeConfigurationRepository;
        this.courseInputValidator = courseInputValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<Semester> getSemestersForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        return semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
    }

    @Transactional(readOnly = true)
    public Semester getSemesterForActiveProfile(Long semesterId) {
        StudentProfile profile = academicContextService.getActiveProfile();
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found: " + semesterId));
        if (!semester.getStudentProfile().getId().equals(profile.getId())) {
            throw new ResourceNotFoundException("Semester does not belong to the active student profile.");
        }
        return semester;
    }

    @Transactional
    public Semester createSemester(
            Integer levelNumber,
            Integer semesterNumber,
            Integer academicYear,
            String programTitle,
            PublicationStatus publicationStatus
    ) {
        StudentProfile profile = academicContextService.getActiveProfile();
        if (semesterRepository.findByStudentProfileIdAndLevelNumberAndSemesterNumberAndAcademicYear(
                profile.getId(), levelNumber, semesterNumber, academicYear
        ).isPresent()) {
            throw new IllegalArgumentException(
                    "Semester Level " + levelNumber + " Semester " + (semesterNumber == 2 ? "II" : "I")
                            + " (" + academicYear + ") already exists for this profile."
            );
        }

        Semester semester = new Semester();
        semester.setStudentProfile(profile);
        semester.setLevelNumber(levelNumber);
        semester.setSemesterNumber(semesterNumber);
        semester.setAcademicYear(academicYear);
        semester.setProgramTitle(HtmlSanitizerUtils.cleanPlainText(programTitle));
        semester.setDisplayTitle(semester.buildCanonicalLabel());
        semester.setPublicationStatus(publicationStatus != null ? publicationStatus : PublicationStatus.UNPUBLISHED);
        return semesterRepository.save(semester);
    }

    @Transactional
    public void deleteSemester(Long semesterId) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        semesterRepository.delete(semester);
    }

    @Transactional
    public Course addCourseToSemester(
            Long semesterId,
            String courseCode,
            String courseName,
            BigDecimal credit,
            CourseType courseType,
            RepeatStatus repeatStatus,
            PublicationStatus publicationStatus,
            String rawLetterGrade
    ) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        String cleanedCode = HtmlSanitizerUtils.cleanPlainText(courseCode).toUpperCase();
        boolean duplicateExists = semester.getCourses().stream()
                .anyMatch(c -> c.getCourseCode() != null && normalizeCode(c.getCourseCode()).equals(normalizeCode(cleanedCode)));
        if (duplicateExists) {
            throw new MyInfoParseException(
                    "Duplicate course entry rejected.",
                    List.of("Course '" + cleanedCode + "' already exists in this semester. Use Edit or Imp / Repeat instead of adding a duplicate entry.")
            );
        }

        Course course = new Course();
        course.setSerialNumber(semester.getCourses().size() + 1);
        applyValidatedCourseFields(course, courseCode, courseName, credit, courseType, repeatStatus, publicationStatus, rawLetterGrade);
        semester.addCourse(course);
        semesterRepository.save(semester);
        return course;
    }

    @Transactional
    public Course updateCourse(
            Long semesterId,
            Long courseId,
            String courseCode,
            String courseName,
            BigDecimal credit,
            CourseType courseType,
            RepeatStatus repeatStatus,
            PublicationStatus publicationStatus,
            String rawLetterGrade
    ) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        if (!course.getSemester().getId().equals(semester.getId())) {
            throw new ResourceNotFoundException("Course does not belong to semester " + semesterId);
        }

        String cleanedCode = HtmlSanitizerUtils.cleanPlainText(courseCode).toUpperCase();
        boolean duplicateExists = semester.getCourses().stream()
                .anyMatch(c -> !c.getId().equals(courseId)
                        && c.getCourseCode() != null
                        && normalizeCode(c.getCourseCode()).equals(normalizeCode(cleanedCode)));
        if (duplicateExists) {
            throw new MyInfoParseException(
                    "Duplicate course entry rejected.",
                    List.of("Another course with code '" + cleanedCode + "' already exists in this semester.")
            );
        }

        applyValidatedCourseFields(course, courseCode, courseName, credit, courseType, repeatStatus, publicationStatus, rawLetterGrade);
        return courseRepository.save(course);
    }

    @Transactional
    public Course recordImprovementOrRepeatResult(
            Long semesterId,
            Long courseId,
            ExamType examType,
            String rawNewGrade
    ) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        if (!course.getSemester().getId().equals(semester.getId())) {
            throw new ResourceNotFoundException("Course does not belong to semester " + semesterId);
        }

        ExamType targetExamType = examType != null ? examType : ExamType.REGULAR;
        String origLg = course.getResolvedOriginalLetterGrade();
        BigDecimal origGp = course.getResolvedOriginalGradePoint();

        if (targetExamType == ExamType.REGULAR) {
            course.setExamType(ExamType.REGULAR);
            course.setReExamLetterGrade(null);
            course.setReExamGradePoint(null);
            course.setLetterGrade(origLg);
            course.setGradePoint(origGp);
            return courseRepository.save(course);
        }

        if (origLg == null || origLg.isBlank() || origGp == null) {
            throw new MyInfoParseException(
                    "Missing original grade.",
                    List.of("Course " + course.getCourseCode() + " has no published original grade yet. Publish the original grade before recording an Improvement or Repeat result.")
            );
        }

        boolean originalIsFail = CourseExamResolution.isEligibleForRepeat(origLg, origGp);
        boolean eligibleForImprovement = CourseExamResolution.isEligibleForImprovement(origLg, origGp);
        if (targetExamType == ExamType.IMPROVEMENT && !eligibleForImprovement) {
            if (originalIsFail) {
                throw new MyInfoParseException(
                        "Improvement examination not applicable.",
                        List.of("Failed courses (F) must be taken as a Repeat Examination instead of Improvement for " + course.getCourseCode() + ".")
                );
            }
            throw new MyInfoParseException(
                    "Improvement examination not applicable.",
                    List.of("Improvement Examination is only allowed for courses with a grade below 2.75 (C+, C, or D). "
                            + course.getCourseCode() + " has grade " + origLg + " (" + origGp + ").")
            );
        }
        if (targetExamType == ExamType.REPEAT && !originalIsFail) {
            throw new MyInfoParseException(
                    "Repeat examination not applicable.",
                    List.of("Repeat Examination is only allowed for failed (F) courses. " + course.getCourseCode() + " has grade " + origLg + ".")
            );
        }

        String trimmedNew = rawNewGrade == null ? "" : rawNewGrade.trim().toUpperCase();
        String newLg = null;
        BigDecimal newGp = null;

        if (!trimmedNew.isEmpty() && !"-".equals(trimmedNew)) {
            Map<String, GradeConfiguration> gradeMap = buildActiveGradeMap();
            GradeConfiguration gc = gradeMap.get(trimmedNew);
            if (gc == null) {
                throw new MyInfoParseException(
                        "Invalid grade.",
                        List.of("Unrecognized letter grade '" + rawNewGrade + "' for course " + course.getCourseCode() + ".")
                );
            }
            newLg = gc.getLetterGrade().trim().toUpperCase();
            newGp = gc.getGradePoint();
        }

        List<ExamAttemptRecord> history = parseExamHistory(course);
        if (history.isEmpty()) {
            history.add(new ExamAttemptRecord(
                    ExamType.REGULAR.getLabel(),
                    origLg,
                    origLg,
                    origLg,
                    originalIsFail ? "Failed" : "Passed",
                    course.getCreatedAt() != null ? course.getCreatedAt().toString() : Instant.now().toString()
            ));
        }

        course.setOriginalLetterGrade(origLg);
        course.setOriginalGradePoint(origGp);
        course.setExamType(targetExamType);
        course.setReExamLetterGrade(newLg);
        course.setReExamGradePoint(newGp);

        CourseExamResolution resolution = course.resolveExam();
        course.setLetterGrade(resolution.effectiveLetterGrade());
        course.setGradePoint(resolution.effectiveGradePoint());
        course.setPublicationStatus(PublicationStatus.PUBLISHED);

        if (newLg != null) {
            history.add(new ExamAttemptRecord(
                    targetExamType.getLabel(),
                    origLg,
                    newLg,
                    resolution.effectiveLetterGrade(),
                    resolution.resultStatus().getLabel(),
                    Instant.now().toString()
            ));
        }
        writeExamHistory(course, history);

        return courseRepository.save(course);
    }

    public List<ExamAttemptRecord> parseExamHistory(Course course) {
        if (course == null || course.getExamHistoryJson() == null || course.getExamHistoryJson().isBlank()) {
            return new ArrayList<>();
        }
        try {
            List<ExamAttemptRecord> list = objectMapper.readValue(
                    course.getExamHistoryJson(),
                    new TypeReference<List<ExamAttemptRecord>>() {}
            );
            return list != null ? new ArrayList<>(list) : new ArrayList<>();
        } catch (Exception ex) {
            return new ArrayList<>();
        }
    }

    private void writeExamHistory(Course course, List<ExamAttemptRecord> history) {
        try {
            String json = objectMapper.writeValueAsString(history);
            if (json.length() > 3950 && history.size() > 1) {
                List<ExamAttemptRecord> trimmed = new ArrayList<>();
                trimmed.add(history.get(0));
                for (int i = Math.max(1, history.size() - 10); i < history.size(); i++) {
                    trimmed.add(history.get(i));
                }
                json = objectMapper.writeValueAsString(trimmed);
            }
            course.setExamHistoryJson(json);
        } catch (Exception ignored) {
            // Preserve existing JSON if serialization unexpectedly fails
        }
    }

    @Transactional
    public void deleteCourse(Long semesterId, Long courseId) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        if (!course.getSemester().getId().equals(semester.getId())) {
            throw new ResourceNotFoundException("Course does not belong to semester " + semesterId);
        }
        semester.removeCourse(course);
        semesterRepository.save(semester);
    }

    @Transactional
    public void toggleManualInclusion(Long semesterId, Long courseId) {
        Semester semester = getSemesterForActiveProfile(semesterId);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        if (!course.getSemester().getId().equals(semester.getId())) {
            throw new ResourceNotFoundException("Course does not belong to semester " + semesterId);
        }
        course.setManuallyIncludedInCgpa(!course.isManuallyIncludedInCgpa());
        courseRepository.save(course);
    }

    private void applyValidatedCourseFields(
            Course course,
            String courseCode,
            String courseName,
            BigDecimal credit,
            CourseType courseType,
            RepeatStatus repeatStatus,
            PublicationStatus publicationStatus,
            String rawLetterGrade
    ) {
        Map<String, GradeConfiguration> gradeMap = buildActiveGradeMap();
        String cleanedCode = HtmlSanitizerUtils.cleanPlainText(courseCode).toUpperCase();
        String cleanedName = HtmlSanitizerUtils.cleanPlainText(courseName);
        String trimmedLg = rawLetterGrade == null ? null : rawLetterGrade.trim();
        PublicationStatus effectivePub = (trimmedLg == null || trimmedLg.isEmpty() || "-".equals(trimmedLg))
                ? PublicationStatus.UNPUBLISHED
                : (publicationStatus != null ? publicationStatus : PublicationStatus.PUBLISHED);

        List<String> errors = courseInputValidator.validateCourseFields(
                cleanedCode,
                cleanedName,
                credit,
                trimmedLg,
                effectivePub,
                gradeMap
        );
        if (!errors.isEmpty()) {
            throw new MyInfoParseException("Course validation failed.", errors);
        }

        course.setCourseCode(cleanedCode);
        course.setCourseName(cleanedName);
        course.setCredit(credit);
        course.setCourseType(courseType != null ? courseType : CourseType.THEORETICAL);
        course.setRepeatStatus(repeatStatus != null ? repeatStatus : RepeatStatus.REGULAR);
        course.setPublicationStatus(effectivePub);

        if (effectivePub == PublicationStatus.UNPUBLISHED) {
            course.setOriginalLetterGrade(null);
            course.setOriginalGradePoint(null);
            course.setLetterGrade(null);
            course.setGradePoint(null);
        } else {
            String normalizedLg = trimmedLg.toUpperCase();
            GradeConfiguration gc = gradeMap.get(normalizedLg);
            course.setOriginalLetterGrade(normalizedLg);
            course.setOriginalGradePoint(gc.getGradePoint());
            CourseExamResolution resolution = course.resolveExam();
            course.setLetterGrade(resolution.effectiveLetterGrade());
            course.setGradePoint(resolution.effectiveGradePoint());
        }
    }

    private String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase().replaceAll("\\s+", " ");
    }

    private Map<String, GradeConfiguration> buildActiveGradeMap() {
        Map<String, GradeConfiguration> map = new HashMap<>();
        for (GradeConfiguration gc : gradeConfigurationRepository.findByActiveTrueOrderByDisplayOrderAsc()) {
            if (gc.getLetterGrade() != null) {
                map.put(gc.getLetterGrade().trim().toUpperCase(), gc);
            }
        }
        return map;
    }
}
