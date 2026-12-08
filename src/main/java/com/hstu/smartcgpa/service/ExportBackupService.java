package com.hstu.smartcgpa.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hstu.smartcgpa.calculator.CourseEvaluationResult;
import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.calculator.SemesterCalculationSummary;
import com.hstu.smartcgpa.dto.BackupBundleDto;
import com.hstu.smartcgpa.exception.InvalidFileUploadException;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.SemesterRepository;
import com.hstu.smartcgpa.util.HtmlSanitizerUtils;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ExportBackupService {

    private static final long MAX_BACKUP_SIZE_BYTES = 10L * 1024L * 1024L;
    private static final Color HSTU_BLUE = new Color(0, 96, 177);
    private static final Color HSTU_LIGHT_BLUE = new Color(217, 235, 250);
    private static final Color HSTU_BORDER = new Color(207, 216, 227);

    private final AcademicContextService academicContextService;
    private final AcademicCalculationService academicCalculationService;
    private final ProfileService profileService;
    private final SemesterRepository semesterRepository;
    private final CourseInputValidator courseInputValidator;
    private final ObjectMapper objectMapper;

    public ExportBackupService(
            AcademicContextService academicContextService,
            AcademicCalculationService academicCalculationService,
            ProfileService profileService,
            SemesterRepository semesterRepository,
            CourseInputValidator courseInputValidator,
            ObjectMapper objectMapper
    ) {
        this.academicContextService = academicContextService;
        this.academicCalculationService = academicCalculationService;
        this.profileService = profileService;
        this.semesterRepository = semesterRepository;
        this.courseInputValidator = courseInputValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public byte[] exportCsvForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        List<Semester> stored = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
        Map<Long, String> courseTypeLabels = new HashMap<>();
        for (Semester s : stored) {
            for (Course c : s.getCourses()) {
                courseTypeLabels.put(c.getId(), c.getCourseType() != null ? c.getCourseType().getLabel() : "Theoretical");
            }
        }

        StringBuilder cleanCsv = new StringBuilder();
        cleanCsv.append("Student Name,Student ID,Department,Session,Overall CGPA,Completed Credits,Registered Credits\n");
        cleanCsv.append(csvCell(profile.getFullName())).append(',')
                .append(csvCell(profile.getStudentId())).append(',')
                .append(csvCell(profile.getDepartment())).append(',')
                .append(csvCell(profile.getAcademicSession())).append(',')
                .append(summary.overallCgpa()).append(',')
                .append(summary.totalIncludedCredits()).append(',')
                .append(summary.totalRegisteredCredits()).append('\n');
        cleanCsv.append('\n');
        cleanCsv.append("Semester,Semester SGPA,Course Code,Course Name,Credit,Type,Examination Type,Original Grade,Imp/Repeat Grade,Effective Grade,Grade Point,Result Status,Included in CGPA,Inclusion Reason\n");

        for (SemesterCalculationSummary sem : summary.semesterSummaries()) {
            String sgpaText = sem.sgpa() != null ? sem.sgpa().toPlainString() : "-";
            for (CourseEvaluationResult eval : sem.courseEvaluations()) {
                var c = eval.course();
                String typeLabel = c.courseId() != null ? courseTypeLabels.getOrDefault(c.courseId(), "Theoretical") : "Theoretical";
                cleanCsv.append(csvCell(sem.displayLabel())).append(',')
                        .append(csvCell(sgpaText)).append(',')
                        .append(csvCell(c.courseCode())).append(',')
                        .append(csvCell(c.courseName())).append(',')
                        .append(c.credit()).append(',')
                        .append(csvCell(typeLabel)).append(',')
                        .append(csvCell(eval.examType() != null ? eval.examType().getLabel() : "Regular")).append(',')
                        .append(csvCell(eval.originalLetterGrade() != null ? eval.originalLetterGrade() : "-")).append(',')
                        .append(csvCell(eval.reExamLetterGrade() != null ? eval.reExamLetterGrade() : "-")).append(',')
                        .append(csvCell(eval.effectiveLetterGrade() != null ? eval.effectiveLetterGrade() : "-")).append(',')
                        .append(eval.effectiveGradePoint() != null ? eval.effectiveGradePoint() : "-").append(',')
                        .append(csvCell(eval.resultStatus() != null ? eval.resultStatus().getLabel() : "Pending")).append(',')
                        .append(eval.includedInCgpa() ? "Yes" : "No").append(',')
                        .append(csvCell(eval.inclusionReason())).append('\n');
            }
        }

        return cleanCsv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdfForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration policy = academicContextService.getRepeatPolicy(profile.getId());
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        List<Semester> stored = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());

        Map<Long, String> courseTypeLabels = new HashMap<>();
        for (Semester s : stored) {
            for (Course c : s.getCourses()) {
                courseTypeLabels.put(c.getId(), c.getCourseType() != null ? c.getCourseType().getLabel() : "Theoretical");
            }
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, HSTU_BLUE);
            Font subTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
            Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, new Color(0, 72, 144));
            Font noticeFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.DARK_GRAY);

            Paragraph uni = new Paragraph("Hajee Mohammad Danesh Science and Technology University (HSTU)", titleFont);
            uni.setAlignment(Element.ALIGN_CENTER);
            doc.add(uni);

            Paragraph subtitle = new Paragraph("HSTU Smart CGPA — Unofficial Student Academic Summary", subTitleFont);
            subtitle.setAlignment(Element.ALIGN_CENTER);
            subtitle.setSpacingAfter(10);
            doc.add(subtitle);

            PdfPTable meta = new PdfPTable(4);
            meta.setWidthPercentage(100);
            meta.setSpacingAfter(10);
            addSummaryCell(meta, "Student Name", profile.getFullName(), boldFont, bodyFont);
            addSummaryCell(meta, "Student ID", safe(profile.getStudentId(), "N/A"), boldFont, bodyFont);
            addSummaryCell(meta, "Department", profile.getDepartment(), boldFont, bodyFont);
            addSummaryCell(meta, "Session", profile.getAcademicSession(), boldFont, bodyFont);
            addSummaryCell(meta, "Overall CGPA", summary.overallCgpa().toPlainString(), boldFont, boldFont);
            addSummaryCell(meta, "Completed Credits", summary.totalIncludedCredits().toPlainString(), boldFont, bodyFont);
            addSummaryCell(meta, "Registered Credits", summary.totalRegisteredCredits().toPlainString(), boldFont, bodyFont);
            addSummaryCell(meta, "Repeat Policy",
                    policy.getPolicyType() != null ? policy.getPolicyType().getLabel() : "Not Selected",
                    boldFont, bodyFont);
            doc.add(meta);

            Paragraph policyNote = new Paragraph("Notice: " + RepeatPolicyConfiguration.DEFAULT_WARNING_MESSAGE, noticeFont);
            policyNote.setSpacingAfter(8);
            doc.add(policyNote);

            for (SemesterCalculationSummary sem : summary.semesterSummaries()) {
                Paragraph semHeader = new Paragraph(
                        sem.displayLabel() + "   |   SGPA: "
                                + (sem.sgpa() != null ? sem.sgpa().toPlainString() : "Unpublished")
                                + "   |   Cumulative CGPA: "
                                + (sem.cumulativeCgpaAfterSemester() != null ? sem.cumulativeCgpaAfterSemester().toPlainString() : "--"),
                        subTitleFont
                );
                semHeader.setSpacingBefore(6);
                semHeader.setSpacingAfter(4);
                doc.add(semHeader);

                PdfPTable table = new PdfPTable(new float[]{1.4f, 3.2f, 0.9f, 1.3f, 1.1f, 0.7f, 0.8f, 1.2f});
                table.setWidthPercentage(100);
                table.setSpacingAfter(8);

                for (String header : new String[]{"Code", "Course Name", "Credit", "Type", "Repeat", "LG", "GP", "CGPA Status"}) {
                    PdfPCell cell = new PdfPCell(new Phrase(header, thFont));
                    cell.setBackgroundColor(HSTU_LIGHT_BLUE);
                    cell.setBorderColor(HSTU_BORDER);
                    cell.setPadding(4);
                    table.addCell(cell);
                }

                for (CourseEvaluationResult eval : sem.courseEvaluations()) {
                    var c = eval.course();
                    String typeLabel = c.courseId() != null ? courseTypeLabels.getOrDefault(c.courseId(), "Theoretical") : "Theoretical";
                    String examLabel = eval.examType() != null && eval.examType() != com.hstu.smartcgpa.model.ExamType.REGULAR
                            ? eval.examType().getLabel()
                            : (c.repeatStatus() != null ? c.repeatStatus().getLabel() : "Regular");
                    addRowCell(table, safe(c.courseCode(), ""), bodyFont);
                    addRowCell(table, safe(c.courseName(), ""), bodyFont);
                    addRowCell(table, c.credit().toPlainString(), bodyFont);
                    addRowCell(table, typeLabel, bodyFont);
                    addRowCell(table, examLabel, bodyFont);
                    addRowCell(table, safe(eval.effectiveLetterGrade(), "-"), boldFont);
                    addRowCell(table, eval.effectiveGradePoint() != null ? eval.effectiveGradePoint().toPlainString() : "-", bodyFont);
                    addRowCell(table, eval.resultStatus() != null ? eval.resultStatus().getLabel() : (eval.includedInCgpa() ? "Included" : "Excluded"), bodyFont);
                }
                doc.add(table);
            }

            Paragraph disclaimer = new Paragraph(
                    "Disclaimer: Generated by HSTU Smart CGPA, an independent student tool. Not an official university transcript.",
                    noticeFont
            );
            disclaimer.setSpacingBefore(10);
            doc.add(disclaimer);

            doc.close();
            return baos.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Failed to generate PDF summary: " + ex.getMessage(), ex);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportJsonBackupForActiveProfile() {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration policy = academicContextService.getRepeatPolicy(profile.getId());
        List<Semester> semesters = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());

        BackupBundleDto bundle = new BackupBundleDto();
        bundle.setExportedAt(Instant.now());
        bundle.setRepeatPolicy(policy.getPolicyType());

        BackupBundleDto.ProfileSnapshot ps = bundle.getProfile();
        ps.setFullName(profile.getFullName());
        ps.setStudentId(profile.getStudentId());
        ps.setDepartment(profile.getDepartment());
        ps.setFaculty(profile.getFaculty());
        ps.setAcademicSession(profile.getAcademicSession());
        ps.setTotalProgramCredits(profile.getTotalProgramCredits());
        ps.setTargetCgpa(profile.getTargetCgpa());

        for (Semester s : semesters) {
            BackupBundleDto.SemesterSnapshot ss = new BackupBundleDto.SemesterSnapshot();
            ss.setLevelNumber(s.getLevelNumber());
            ss.setSemesterNumber(s.getSemesterNumber());
            ss.setAcademicYear(s.getAcademicYear());
            ss.setProgramTitle(s.getProgramTitle());
            ss.setPublicationStatus(s.getPublicationStatus());
            for (Course c : s.getCourses()) {
                BackupBundleDto.CourseSnapshot cs = new BackupBundleDto.CourseSnapshot();
                cs.setSerialNumber(c.getSerialNumber());
                cs.setExternalRecordId(c.getExternalRecordId());
                cs.setCourseCode(c.getCourseCode());
                cs.setCourseName(c.getCourseName());
                cs.setCredit(c.getCredit());
                cs.setCourseType(c.getCourseType());
                cs.setRepeatStatus(c.getRepeatStatus());
                cs.setLetterGrade(c.getLetterGrade());
                cs.setGradePoint(c.getGradePoint());
                cs.setPublicationStatus(c.getPublicationStatus());
                cs.setManuallyIncludedInCgpa(c.isManuallyIncludedInCgpa());
                cs.setExamType(c.getExamType());
                cs.setOriginalLetterGrade(c.getResolvedOriginalLetterGrade());
                cs.setOriginalGradePoint(c.getResolvedOriginalGradePoint());
                cs.setReExamLetterGrade(c.getReExamLetterGrade());
                cs.setReExamGradePoint(c.getReExamGradePoint());
                cs.setExamHistoryJson(c.getExamHistoryJson());
                ss.getCourses().add(cs);
            }
            bundle.getSemesters().add(ss);
        }

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(bundle);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to serialize JSON backup.", ex);
        }
    }

    @Transactional
    public StudentProfile importJsonBackup(MultipartFile file, boolean createAsNewProfile) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileUploadException("Please select a .json backup file to import.");
        }
        if (file.getSize() > MAX_BACKUP_SIZE_BYTES) {
            throw new InvalidFileUploadException("Backup file exceeds the 10 MB security limit.");
        }
        String rawName = file.getOriginalFilename() == null ? "backup.json" : Path.of(file.getOriginalFilename()).getFileName().toString();
        if (!rawName.toLowerCase(Locale.ROOT).endsWith(".json")) {
            throw new InvalidFileUploadException("Invalid backup file type. Please upload a .json file.");
        }

        BackupBundleDto bundle;
        try {
            bundle = objectMapper.readValue(file.getBytes(), BackupBundleDto.class);
        } catch (IOException ex) {
            throw new MyInfoParseException("Invalid JSON backup format: " + ex.getMessage());
        }

        if (bundle == null || bundle.getProfile() == null || bundle.getSemesters() == null) {
            throw new MyInfoParseException("Backup JSON is missing required profile or semesters fields.");
        }

        BackupBundleDto.ProfileSnapshot ps = bundle.getProfile();
        String fullName = safe(HtmlSanitizerUtils.cleanPlainText(ps.getFullName()), "Imported Student");
        String dept = safe(HtmlSanitizerUtils.cleanPlainText(ps.getDepartment()), "Not Set");
        String session = safe(HtmlSanitizerUtils.cleanPlainText(ps.getAcademicSession()), "Not Set");

        StudentProfile targetProfile;
        if (createAsNewProfile) {
            targetProfile = profileService.createProfile(
                    fullName,
                    ps.getStudentId(),
                    dept,
                    ps.getFaculty(),
                    session,
                    ps.getTotalProgramCredits(),
                    ps.getTargetCgpa()
            );
        } else {
            StudentProfile active = academicContextService.getActiveProfile();
            targetProfile = profileService.updateActiveProfile(
                    active.getId(),
                    fullName,
                    ps.getStudentId(),
                    dept,
                    ps.getFaculty(),
                    session,
                    ps.getTotalProgramCredits(),
                    ps.getTargetCgpa()
            );
        }

        if (bundle.getRepeatPolicy() != null) {
            profileService.updateRepeatPolicy(targetProfile.getId(), bundle.getRepeatPolicy());
        }

        Map<String, GradeConfiguration> gradeMap = new HashMap<>();
        for (GradeConfiguration gc : academicContextService.getGradingScale()) {
            if (gc.getLetterGrade() != null) {
                gradeMap.put(gc.getLetterGrade().trim().toUpperCase(Locale.ROOT), gc);
            }
        }

        List<String> validationErrors = new ArrayList<>();
        for (BackupBundleDto.SemesterSnapshot ss : bundle.getSemesters()) {
            if (ss.getLevelNumber() == null || ss.getLevelNumber() < 1 || ss.getLevelNumber() > 4
                    || ss.getSemesterNumber() == null || (ss.getSemesterNumber() != 1 && ss.getSemesterNumber() != 2)
                    || ss.getAcademicYear() == null || ss.getAcademicYear() < 2000 || ss.getAcademicYear() > 2100) {
                validationErrors.add("Invalid semester metadata in backup JSON.");
                continue;
            }

            Semester semester = semesterRepository
                    .findByStudentProfileIdAndLevelNumberAndSemesterNumberAndAcademicYear(
                            targetProfile.getId(), ss.getLevelNumber(), ss.getSemesterNumber(), ss.getAcademicYear()
                    )
                    .orElseGet(() -> {
                        Semester created = new Semester();
                        created.setStudentProfile(targetProfile);
                        created.setLevelNumber(ss.getLevelNumber());
                        created.setSemesterNumber(ss.getSemesterNumber());
                        created.setAcademicYear(ss.getAcademicYear());
                        return created;
                    });
            semester.setProgramTitle(HtmlSanitizerUtils.cleanPlainText(ss.getProgramTitle()));
            semester.setDisplayTitle(semester.buildCanonicalLabel());
            semester.setPublicationStatus(ss.getPublicationStatus() != null ? ss.getPublicationStatus() : PublicationStatus.UNPUBLISHED);

            if (ss.getCourses() != null) {
                for (BackupBundleDto.CourseSnapshot cs : ss.getCourses()) {
                    PublicationStatus cPub = cs.getPublicationStatus() != null ? cs.getPublicationStatus() : PublicationStatus.UNPUBLISHED;
                    String lg = cs.getLetterGrade() != null && !cs.getLetterGrade().isBlank() && !"-".equals(cs.getLetterGrade().trim())
                            ? cs.getLetterGrade().trim().toUpperCase(Locale.ROOT)
                            : null;
                    if (lg == null) {
                        cPub = PublicationStatus.UNPUBLISHED;
                    }
                    List<String> rowErrs = courseInputValidator.validateCourseFields(
                            cs.getCourseCode(), cs.getCourseName(), cs.getCredit(), lg, cPub, gradeMap
                    );
                    if (!rowErrs.isEmpty()) {
                        validationErrors.addAll(rowErrs);
                        continue;
                    }

                    String cleanCode = HtmlSanitizerUtils.cleanPlainText(cs.getCourseCode()).toUpperCase(Locale.ROOT);
                    Course course = semester.getCourses().stream()
                            .filter(existing -> existing.getCourseCode() != null && existing.getCourseCode().equalsIgnoreCase(cleanCode))
                            .findFirst()
                            .orElseGet(() -> {
                                Course nc = new Course();
                                semester.addCourse(nc);
                                return nc;
                            });
                    course.setSerialNumber(cs.getSerialNumber());
                    course.setExternalRecordId(HtmlSanitizerUtils.cleanPlainText(cs.getExternalRecordId()));
                    course.setCourseCode(cleanCode);
                    course.setCourseName(HtmlSanitizerUtils.cleanPlainText(cs.getCourseName()));
                    course.setCredit(cs.getCredit());
                    course.setCourseType(cs.getCourseType() != null ? cs.getCourseType() : CourseType.THEORETICAL);
                    course.setRepeatStatus(cs.getRepeatStatus() != null ? cs.getRepeatStatus() : RepeatStatus.REGULAR);
                    course.setManuallyIncludedInCgpa(cs.isManuallyIncludedInCgpa());

                    course.setExamType(cs.getExamType() != null ? cs.getExamType() : com.hstu.smartcgpa.model.ExamType.REGULAR);
                    course.setExamHistoryJson(cs.getExamHistoryJson());
                    if (lg == null) {
                        course.setOriginalLetterGrade(null);
                        course.setOriginalGradePoint(null);
                        course.setReExamLetterGrade(null);
                        course.setReExamGradePoint(null);
                        course.setLetterGrade(null);
                        course.setGradePoint(null);
                        course.setPublicationStatus(PublicationStatus.UNPUBLISHED);
                    } else {
                        String origLg = cs.getOriginalLetterGrade() != null && !cs.getOriginalLetterGrade().isBlank()
                                ? cs.getOriginalLetterGrade().trim().toUpperCase(Locale.ROOT)
                                : lg;
                        GradeConfiguration origGc = gradeMap.get(origLg);
                        course.setOriginalLetterGrade(origLg);
                        course.setOriginalGradePoint(origGc != null ? origGc.getGradePoint() : cs.getOriginalGradePoint());

                        String reLg = cs.getReExamLetterGrade() != null && !cs.getReExamLetterGrade().isBlank()
                                ? cs.getReExamLetterGrade().trim().toUpperCase(Locale.ROOT)
                                : null;
                        GradeConfiguration reGc = reLg != null ? gradeMap.get(reLg) : null;
                        course.setReExamLetterGrade(reLg);
                        course.setReExamGradePoint(reGc != null ? reGc.getGradePoint() : cs.getReExamGradePoint());

                        var resolved = course.resolveExam();
                        course.setLetterGrade(resolved.effectiveLetterGrade());
                        course.setGradePoint(resolved.effectiveGradePoint());
                        course.setPublicationStatus(cPub);
                    }
                }
            }
            if (!validationErrors.isEmpty()) {
                throw new MyInfoParseException("Backup validation failed.", validationErrors);
            }
            semesterRepository.save(semester);
        }

        return targetProfile;
    }

    String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String sanitized = raw.replace("\r", " ").replace("\n", " ");
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }

    private void addSummaryCell(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(HSTU_BORDER);
        cell.setPadding(5);
        Paragraph p1 = new Paragraph(label, labelFont);
        Paragraph p2 = new Paragraph(safe(value, "-"), valueFont);
        cell.addElement(p1);
        cell.addElement(p2);
        table.addCell(cell);
    }

    private void addRowCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(safe(text, ""), font));
        cell.setBorderColor(HSTU_BORDER);
        cell.setPadding(4);
        table.addCell(cell);
    }

    private String safe(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val;
    }
}
