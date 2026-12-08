package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.dto.ParsedCourseDto;
import com.hstu.smartcgpa.dto.ParsedSemesterDto;
import com.hstu.smartcgpa.exception.DuplicateImportException;
import com.hstu.smartcgpa.exception.InvalidFileUploadException;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.ImportHistory;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ImportService;
import com.hstu.smartcgpa.service.ProfileService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/import")
public class ImportController {

    private final ImportService importService;
    private final AcademicContextService academicContextService;
    private final ProfileService profileService;

    public ImportController(
            ImportService importService,
            AcademicContextService academicContextService,
            ProfileService profileService
    ) {
        this.importService = importService;
        this.academicContextService = academicContextService;
        this.profileService = profileService;
    }

    @GetMapping
    public String showImportPage(Model model) {
        populateImportModel(model);
        return "import-results";
    }

    @PostMapping("/preview")
    public String previewUploadedFile(@RequestParam("file") MultipartFile file, Model model) {
        populateImportModel(model);
        try {
            ImportPreviewDto preview = importService.parseUploadPreview(file);
            model.addAttribute("preview", preview);
        } catch (InvalidFileUploadException | MyInfoParseException ex) {
            model.addAttribute("uploadError", ex.getMessage());
            if (ex instanceof MyInfoParseException parseEx && !parseEx.getParseErrors().isEmpty()) {
                model.addAttribute("uploadErrorDetails", parseEx.getParseErrors());
            }
        }
        return "import-results";
    }

    @PostMapping("/confirm")
    public String confirmImport(
            @ModelAttribute("preview") ImportPreviewDto preview,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            ImportHistory history = importService.confirmAndSaveImport(preview);
            redirectAttributes.addFlashAttribute("importSuccess", history.getStatusMessage());
            return "redirect:/import";
        } catch (MyInfoParseException | DuplicateImportException ex) {
            populateImportModel(model);
            model.addAttribute("preview", preview);
            model.addAttribute("uploadError", ex.getMessage());
            if (ex instanceof MyInfoParseException parseEx) {
                model.addAttribute("uploadErrorDetails", parseEx.getParseErrors());
            }
            return "import-results";
        }
    }

    @PostMapping("/manual")
    public String addManualCourse(
            @RequestParam("levelNumber") Integer levelNumber,
            @RequestParam("semesterNumber") Integer semesterNumber,
            @RequestParam("academicYear") Integer academicYear,
            @RequestParam("publicationStatus") PublicationStatus publicationStatus,
            @RequestParam("courseCode") String courseCode,
            @RequestParam("courseName") String courseName,
            @RequestParam("credit") BigDecimal credit,
            @RequestParam("courseType") CourseType courseType,
            @RequestParam("repeatStatus") RepeatStatus repeatStatus,
            @RequestParam(value = "letterGrade", required = false) String letterGrade,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        ParsedCourseDto courseDto = new ParsedCourseDto();
        courseDto.setSerialNumber(1);
        courseDto.setCourseCode(courseCode);
        courseDto.setCourseName(courseName);
        courseDto.setCredit(credit);
        courseDto.setCourseType(courseType);
        courseDto.setRepeatStatus(repeatStatus);
        courseDto.setLetterGrade(letterGrade);
        courseDto.setPublicationStatus(publicationStatus);

        ParsedSemesterDto semesterDto = new ParsedSemesterDto();
        semesterDto.setLevelNumber(levelNumber);
        semesterDto.setSemesterNumber(semesterNumber);
        semesterDto.setAcademicYear(academicYear);
        semesterDto.setPublicationStatus(publicationStatus);
        semesterDto.setProgramTitle("Manual Entry");
        semesterDto.setCourses(List.of(courseDto));

        ImportPreviewDto manualPreview = new ImportPreviewDto();
        manualPreview.setFileName("manual-entry");
        manualPreview.setFileType("MANUAL");
        manualPreview.setSemesters(List.of(semesterDto));
        manualPreview.setOverwriteExistingOnConfirm(true);

        try {
            ImportHistory history = importService.confirmAndSaveImport(manualPreview);
            redirectAttributes.addFlashAttribute("importSuccess", history.getStatusMessage());
            return "redirect:/import";
        } catch (MyInfoParseException ex) {
            populateImportModel(model);
            model.addAttribute("uploadError", ex.getMessage());
            model.addAttribute("uploadErrorDetails", ex.getParseErrors());
            return "import-results";
        }
    }

    private void populateImportModel(Model model) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", "import");
        model.addAttribute("breadcrumbLabel", "Import Results");
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
        model.addAttribute("availableGrades", academicContextService.getGradingScale());
        model.addAttribute("courseTypes", CourseType.values());
        model.addAttribute("repeatStatuses", RepeatStatus.values());
        model.addAttribute("publicationStatuses", PublicationStatus.values());
        model.addAttribute("importHistory", importService.getImportHistoryForActiveProfile());
    }
}
