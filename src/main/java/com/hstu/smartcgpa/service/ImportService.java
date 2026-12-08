package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.dto.ParsedCourseDto;
import com.hstu.smartcgpa.dto.ParsedSemesterDto;
import com.hstu.smartcgpa.exception.DuplicateImportException;
import com.hstu.smartcgpa.exception.InvalidFileUploadException;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.ImportHistory;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.parser.MhtmlExtractor;
import com.hstu.smartcgpa.parser.MyInfoHtmlParser;
import com.hstu.smartcgpa.repository.GradeConfigurationRepository;
import com.hstu.smartcgpa.repository.ImportHistoryRepository;
import com.hstu.smartcgpa.repository.SemesterRepository;
import com.hstu.smartcgpa.repository.StudentProfileRepository;
import com.hstu.smartcgpa.util.HashUtils;
import com.hstu.smartcgpa.util.HtmlSanitizerUtils;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class ImportService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;

    private final MhtmlExtractor mhtmlExtractor;
    private final MyInfoHtmlParser myInfoHtmlParser;
    private final AcademicContextService academicContextService;
    private final ProfileService profileService;
    private final GradeConfigurationRepository gradeConfigurationRepository;
    private final SemesterRepository semesterRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ImportHistoryRepository importHistoryRepository;
    private final CourseInputValidator courseInputValidator;

    public ImportService(
            MhtmlExtractor mhtmlExtractor,
            MyInfoHtmlParser myInfoHtmlParser,
            AcademicContextService academicContextService,
            ProfileService profileService,
            GradeConfigurationRepository gradeConfigurationRepository,
            SemesterRepository semesterRepository,
            StudentProfileRepository studentProfileRepository,
            ImportHistoryRepository importHistoryRepository,
            CourseInputValidator courseInputValidator
    ) {
        this.mhtmlExtractor = mhtmlExtractor;
        this.myInfoHtmlParser = myInfoHtmlParser;
        this.academicContextService = academicContextService;
        this.profileService = profileService;
        this.gradeConfigurationRepository = gradeConfigurationRepository;
        this.semesterRepository = semesterRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.importHistoryRepository = importHistoryRepository;
        this.courseInputValidator = courseInputValidator;
    }

    @Transactional(readOnly = true)
    public ImportPreviewDto parseUploadPreview(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileUploadException("Please select an HTML or MHT/MHTML file to import.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileUploadException("Uploaded file exceeds the 10 MB security limit.");
        }

        String rawName = file.getOriginalFilename() == null ? "myinfo-results.html" : file.getOriginalFilename();
        String safeFileName = sanitizeFileName(rawName);
        String ext = extractExtension(safeFileName);

        boolean isMhtml = "mht".equals(ext) || "mhtml".equals(ext);
        boolean isHtml = "html".equals(ext) || "htm".equals(ext);
        if (!isHtml && !isMhtml) {
            throw new InvalidFileUploadException(
                    "Unsupported file type '." + ext + "'. Please upload a saved MyInfo .html, .htm, .mht, or .mhtml file."
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new InvalidFileUploadException("Failed to read uploaded file bytes.");
        }

        String sha256 = HashUtils.sha256Hex(bytes);
        String htmlContent = isMhtml
                ? mhtmlExtractor.extractHtml(bytes)
                : new String(bytes, StandardCharsets.UTF_8);

        List<GradeConfiguration> grades = gradeConfigurationRepository.findByActiveTrueOrderByDisplayOrderAsc();
        ImportPreviewDto preview = myInfoHtmlParser.parse(htmlContent, grades);
        preview.setFileName(safeFileName);
        preview.setFileType(isMhtml ? "MHTML" : "HTML");
        preview.setFileSha256(sha256);

        StudentProfile activeProfile = academicContextService.getActiveProfile();
        Optional<StudentProfile> matchedExisting = findMatchingProfile(preview, activeProfile);
        StudentProfile targetForDuplicateCheck = matchedExisting.orElse(activeProfile);
        boolean willCreateNewProfile = matchedExisting.isEmpty() && shouldCreateNewProfileForImport(preview, activeProfile);

        if (!willCreateNewProfile) {
            Optional<ImportHistory> previous = importHistoryRepository
                    .findFirstByStudentProfileIdAndFileSha256AndDuplicateDetectedFalse(targetForDuplicateCheck.getId(), sha256);
            if (previous.isPresent()) {
                preview.setDuplicateFileDetected(true);
                preview.setDuplicateWarning(
                        "This exact file (SHA-256 match) was already imported on " + previous.get().getImportedAt()
                                + ". Check 'Update existing semesters if already imported' to re-apply edits."
                );
            }
        }

        return preview;
    }

    @Transactional(noRollbackFor = DuplicateImportException.class)
    public ImportHistory confirmAndSaveImport(ImportPreviewDto preview) {
        if (preview == null || preview.getSemesters() == null || preview.getSemesters().isEmpty()) {
            throw new MyInfoParseException("No semester data was submitted for import.");
        }

        StudentProfile activeProfile = academicContextService.getActiveProfile();
        List<GradeConfiguration> activeGrades = gradeConfigurationRepository.findByActiveTrueOrderByDisplayOrderAsc();
        Map<String, GradeConfiguration> gradeMap = new HashMap<>();
        for (GradeConfiguration gc : activeGrades) {
            if (gc.getLetterGrade() != null) {
                gradeMap.put(gc.getLetterGrade().trim().toUpperCase(), gc);
            }
        }

        validatePreviewBeforeSave(preview, gradeMap);

        StudentProfile profile = resolveOrSwitchTargetProfile(preview, activeProfile);

        String sha256 = (preview.getFileSha256() != null && !preview.getFileSha256().isBlank())
                ? preview.getFileSha256()
                : HashUtils.sha256Hex("manual-" + System.nanoTime());

        boolean previousImportExists = importHistoryRepository
                .findFirstByStudentProfileIdAndFileSha256AndDuplicateDetectedFalse(profile.getId(), sha256)
                .isPresent();

        if (previousImportExists && !preview.isOverwriteExistingOnConfirm()) {
            ImportHistory blocked = new ImportHistory();
            blocked.setStudentProfile(profile);
            blocked.setFileName(sanitizeFileName(preview.getFileName()));
            blocked.setFileType(preview.getFileType() == null ? "HTML" : preview.getFileType());
            blocked.setFileSha256(sha256);
            blocked.setImportedSemestersCount(0);
            blocked.setImportedCoursesCount(0);
            blocked.setDuplicateDetected(true);
            blocked.setStatusMessage("Blocked duplicate file import without overwrite confirmation.");
            importHistoryRepository.save(blocked);
            throw new DuplicateImportException(
                    "Duplicate import detected for '" + blocked.getFileName()
                            + "'. Enable update/overwrite confirmation if you intentionally want to re-import."
            );
        }

        applyDetectedMetadata(profile, preview);

        int savedSemesters = 0;
        int savedCourses = 0;

        for (ParsedSemesterDto semDto : preview.getSemesters()) {
            Semester semester = semesterRepository
                    .findByStudentProfileIdAndLevelNumberAndSemesterNumberAndAcademicYear(
                            profile.getId(),
                            semDto.getLevelNumber(),
                            semDto.getSemesterNumber(),
                            semDto.getAcademicYear()
                    )
                    .orElseGet(() -> {
                        Semester created = new Semester();
                        created.setStudentProfile(profile);
                        created.setLevelNumber(semDto.getLevelNumber());
                        created.setSemesterNumber(semDto.getSemesterNumber());
                        created.setAcademicYear(semDto.getAcademicYear());
                        return created;
                    });

            semester.setProgramTitle(HtmlSanitizerUtils.cleanPlainText(semDto.getProgramTitle()));
            semester.setDisplayTitle(semester.buildCanonicalLabel());
            semester.setPublicationStatus(semDto.getPublicationStatus());

            for (ParsedCourseDto courseDto : semDto.getCourses()) {
                Course course = findExistingCourseInSemester(semester, courseDto)
                        .orElseGet(() -> {
                            Course created = new Course();
                            semester.addCourse(created);
                            return created;
                        });

                course.setSerialNumber(courseDto.getSerialNumber());
                course.setExternalRecordId(emptyToNull(courseDto.getExternalRecordId()));
                course.setCourseCode(HtmlSanitizerUtils.cleanPlainText(courseDto.getCourseCode()).toUpperCase());
                course.setCourseName(HtmlSanitizerUtils.cleanPlainText(courseDto.getCourseName()));
                course.setCredit(courseDto.getCredit());
                course.setCourseType(courseDto.getCourseType());
                course.setRepeatStatus(courseDto.getRepeatStatus());

                String rawLg = emptyToNull(courseDto.getLetterGrade());
                if (rawLg == null || "-".equals(rawLg)) {
                    course.setOriginalLetterGrade(null);
                    course.setOriginalGradePoint(null);
                    course.setLetterGrade(null);
                    course.setGradePoint(null);
                    course.setPublicationStatus(PublicationStatus.UNPUBLISHED);
                } else {
                    String normalizedLg = rawLg.trim().toUpperCase();
                    GradeConfiguration gc = gradeMap.get(normalizedLg);
                    java.math.BigDecimal gp = gc != null ? gc.getGradePoint() : null;
                    course.setOriginalLetterGrade(normalizedLg);
                    course.setOriginalGradePoint(gp);
                    var resolved = course.resolveExam();
                    course.setLetterGrade(resolved.effectiveLetterGrade());
                    course.setGradePoint(resolved.effectiveGradePoint());
                    course.setPublicationStatus(
                            semDto.getPublicationStatus() == PublicationStatus.PUBLISHED
                                    ? PublicationStatus.PUBLISHED
                                    : courseDto.getPublicationStatus()
                    );
                }
                savedCourses++;
            }

            semesterRepository.save(semester);
            savedSemesters++;
        }

        ImportHistory history = new ImportHistory();
        history.setStudentProfile(profile);
        history.setFileName(sanitizeFileName(preview.getFileName()));
        history.setFileType(preview.getFileType() == null ? "HTML" : preview.getFileType());
        history.setFileSha256(sha256);
        history.setImportedSemestersCount(savedSemesters);
        history.setImportedCoursesCount(savedCourses);
        history.setDuplicateDetected(false);
        history.setStatusMessage("Successfully imported " + savedSemesters + " semesters and " + savedCourses + " courses.");
        return importHistoryRepository.save(history);
    }

    @Transactional(readOnly = true)
    public List<ImportHistory> getImportHistoryForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        return importHistoryRepository.findByStudentProfileIdOrderByImportedAtDesc(profile.getId());
    }

    private void validatePreviewBeforeSave(ImportPreviewDto preview, Map<String, GradeConfiguration> gradeMap) {
        List<String> errors = new ArrayList<>();
        for (int sIdx = 0; sIdx < preview.getSemesters().size(); sIdx++) {
            ParsedSemesterDto sem = preview.getSemesters().get(sIdx);
            sem.getPanelErrors().clear();

            if (sem.getLevelNumber() == null || sem.getLevelNumber() < 1 || sem.getLevelNumber() > 6) {
                String msg = "Semester #" + (sIdx + 1) + ": Level must be between 1 and 6.";
                sem.getPanelErrors().add(msg);
                errors.add(msg);
            }
            if (sem.getSemesterNumber() == null || (sem.getSemesterNumber() != 1 && sem.getSemesterNumber() != 2)) {
                String msg = "Semester #" + (sIdx + 1) + ": Semester must be 1 (I) or 2 (II).";
                sem.getPanelErrors().add(msg);
                errors.add(msg);
            }
            if (sem.getAcademicYear() == null || sem.getAcademicYear() < 2000 || sem.getAcademicYear() > 2100) {
                String msg = "Semester #" + (sIdx + 1) + ": Academic year must be between 2000 and 2100.";
                sem.getPanelErrors().add(msg);
                errors.add(msg);
            }
            if (sem.getCourses() == null || sem.getCourses().isEmpty()) {
                String msg = sem.getCanonicalLabel() + ": Must contain at least one course.";
                sem.getPanelErrors().add(msg);
                errors.add(msg);
                continue;
            }

            for (int cIdx = 0; cIdx < sem.getCourses().size(); cIdx++) {
                ParsedCourseDto c = sem.getCourses().get(cIdx);
                c.getRowErrors().clear();

                String lg = emptyToNull(c.getLetterGrade());
                PublicationStatus effectiveCoursePub = (lg == null || "-".equals(lg))
                        ? PublicationStatus.UNPUBLISHED
                        : sem.getPublicationStatus();
                c.setPublicationStatus(effectiveCoursePub);

                List<String> rowErrors = courseInputValidator.validateCourseFields(
                        c.getCourseCode(),
                        c.getCourseName(),
                        c.getCredit(),
                        lg,
                        effectiveCoursePub,
                        gradeMap
                );
                if (!rowErrors.isEmpty()) {
                    c.getRowErrors().addAll(rowErrors);
                    for (String err : rowErrors) {
                        errors.add(sem.getCanonicalLabel() + " Row " + (cIdx + 1) + ": " + err);
                    }
                }
            }
        }

        if (!errors.isEmpty()) {
            preview.setValidationErrors(errors);
            throw new MyInfoParseException("Import validation failed. Please review and fix the highlighted fields.", errors);
        }
    }

    private Optional<Course> findExistingCourseInSemester(Semester semester, ParsedCourseDto dto) {
        String extId = emptyToNull(dto.getExternalRecordId());
        if (extId != null) {
            Optional<Course> byExt = semester.getCourses().stream()
                    .filter(c -> extId.equals(c.getExternalRecordId()))
                    .findFirst();
            if (byExt.isPresent()) {
                return byExt;
            }
        }
        String code = HtmlSanitizerUtils.cleanPlainText(dto.getCourseCode());
        return semester.getCourses().stream()
                .filter(c -> c.getCourseCode() != null && c.getCourseCode().equalsIgnoreCase(code))
                .findFirst();
    }

    private String sanitizeFileName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "myinfo-results.html";
        }
        String fileNameOnly = Path.of(rawName).getFileName().toString();
        return HtmlSanitizerUtils.cleanPlainText(fileNameOnly);
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private Optional<StudentProfile> findMatchingProfile(ImportPreviewDto preview, StudentProfile activeProfile) {
        String detId = emptyToNull(preview.getDetectedStudentId());
        String detName = emptyToNull(preview.getDetectedStudentName());
        if (detId == null && detName == null) {
            return Optional.of(activeProfile);
        }
        List<StudentProfile> all = studentProfileRepository.findAllByOrderByIdAsc();
        if (detId != null) {
            Optional<StudentProfile> byId = all.stream()
                    .filter(p -> p.getStudentId() != null && detId.equalsIgnoreCase(p.getStudentId().trim()))
                    .findFirst();
            if (byId.isPresent()) {
                return byId;
            }
        }
        if (detName != null) {
            return all.stream()
                    .filter(p -> p.getFullName() != null && detName.equalsIgnoreCase(p.getFullName().trim()))
                    .filter(p -> detId == null || p.getStudentId() == null || p.getStudentId().isBlank()
                            || detId.equalsIgnoreCase(p.getStudentId().trim()))
                    .findFirst();
        }
        return Optional.empty();
    }

    private boolean shouldCreateNewProfileForImport(ImportPreviewDto preview, StudentProfile activeProfile) {
        String detId = emptyToNull(preview.getDetectedStudentId());
        String detName = emptyToNull(preview.getDetectedStudentName());
        if (detId == null && detName == null) {
            return false;
        }
        boolean isUntouchedDefault = "HSTU Student".equals(activeProfile.getFullName())
                && emptyToNull(activeProfile.getStudentId()) == null
                && semesterRepository.findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(
                        activeProfile.getId()
                ).isEmpty();
        if (isUntouchedDefault) {
            return false;
        }
        String activeId = emptyToNull(activeProfile.getStudentId());
        boolean sameName = detName != null && activeProfile.getFullName() != null
                && detName.equalsIgnoreCase(activeProfile.getFullName().trim());
        boolean idDiffers = detId != null && activeId != null && !detId.equalsIgnoreCase(activeId);
        boolean nameDiffers = detName != null && !"HSTU Student".equals(activeProfile.getFullName()) && !sameName;
        boolean hasSemesters = !semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(activeProfile.getId())
                .isEmpty();
        return idDiffers || nameDiffers || (detId != null && activeId == null && !sameName && hasSemesters);
    }

    private StudentProfile resolveOrSwitchTargetProfile(ImportPreviewDto preview, StudentProfile activeProfile) {
        Optional<StudentProfile> matched = findMatchingProfile(preview, activeProfile);
        if (matched.isPresent()) {
            StudentProfile target = matched.get();
            if (!target.getId().equals(activeProfile.getId())) {
                profileService.switchActiveProfile(target.getId());
            }
            return target;
        }
        if (shouldCreateNewProfileForImport(preview, activeProfile)) {
            String detName = emptyToNull(preview.getDetectedStudentName());
            String detId = emptyToNull(preview.getDetectedStudentId());
            String detDept = emptyToNull(preview.getDetectedDepartment());
            String detSession = emptyToNull(preview.getDetectedSession());
            String fullName = detName != null ? HtmlSanitizerUtils.cleanPlainText(detName) : ("Student " + detId);
            String dept = detDept != null ? HtmlSanitizerUtils.cleanPlainText(detDept) : "Not Set";
            String session = detSession != null ? HtmlSanitizerUtils.cleanPlainText(detSession) : "Not Set";
            return profileService.createProfile(
                    fullName,
                    detId,
                    dept,
                    detDept != null ? inferHstuFaculty(dept) : null,
                    session,
                    null,
                    null
            );
        }
        return activeProfile;
    }

    private void applyDetectedMetadata(StudentProfile profile, ImportPreviewDto preview) {
        boolean changed = false;
        String detName = emptyToNull(preview.getDetectedStudentName());
        String detId = emptyToNull(preview.getDetectedStudentId());
        String detDept = emptyToNull(preview.getDetectedDepartment());
        String detSession = emptyToNull(preview.getDetectedSession());

        if (detName != null) {
            profile.setFullName(HtmlSanitizerUtils.cleanPlainText(detName));
            changed = true;
        }
        if (detId != null) {
            profile.setStudentId(HtmlSanitizerUtils.cleanPlainText(detId));
            changed = true;
        }
        if (detDept != null) {
            String cleanDept = HtmlSanitizerUtils.cleanPlainText(detDept);
            profile.setDepartment(cleanDept);
            profile.setFaculty(inferHstuFaculty(cleanDept));
            changed = true;
        }
        if (detSession != null) {
            profile.setAcademicSession(HtmlSanitizerUtils.cleanPlainText(detSession));
            changed = true;
        }
        if (changed) {
            studentProfileRepository.save(profile);
        }
    }

    private String inferHstuFaculty(String departmentOrProgram) {
        if (departmentOrProgram == null || departmentOrProgram.isBlank()
                || "Not Set".equalsIgnoreCase(departmentOrProgram.trim())) {
            return null;
        }
        String t = departmentOrProgram.toLowerCase(Locale.ROOT);
        if (t.contains("computer science") || t.contains("cse") || t.contains("electronics and communication") || t.contains("ece")) {
            return "Faculty of Computer Science and Engineering";
        }
        if (t.contains("electrical") || t.contains("eee") || t.contains("mechanical") || t.contains("civil") || t.contains("food") || t.contains("architecture")) {
            return "Faculty of Engineering";
        }
        if (t.contains("agriculture") || t.contains("agronomy") || t.contains("horticulture") || t.contains("soil")) {
            return "Faculty of Agriculture";
        }
        if (t.contains("fisheries") || t.contains("aquaculture")) {
            return "Faculty of Fisheries";
        }
        if (t.contains("veterinary") || t.contains("dvm") || t.contains("animal")) {
            return "Faculty of Veterinary and Animal Science";
        }
        if (t.contains("business") || t.contains("bba") || t.contains("accounting") || t.contains("finance") || t.contains("management") || t.contains("marketing")) {
            return "Faculty of Business Studies";
        }
        if (t.contains("economics") || t.contains("sociology") || t.contains("english") || t.contains("development studies")) {
            return "Faculty of Social Science and Humanities";
        }
        if (t.contains("physics") || t.contains("chemistry") || t.contains("mathematics") || t.contains("statistics")) {
            return "Faculty of Science";
        }
        return "HSTU Academic Faculty";
    }

    private String emptyToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
