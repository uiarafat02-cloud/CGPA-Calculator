package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.calculator.CourseEvaluationResult;
import com.hstu.smartcgpa.calculator.ExamAttemptRecord;
import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.calculator.SemesterCalculationSummary;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.Course;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.ExamType;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicCalculationService;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ProfileService;
import com.hstu.smartcgpa.service.SemesterService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/semesters")
public class SemesterController {

    private final SemesterService semesterService;
    private final AcademicContextService academicContextService;
    private final AcademicCalculationService academicCalculationService;
    private final ProfileService profileService;

    public SemesterController(
            SemesterService semesterService,
            AcademicContextService academicContextService,
            AcademicCalculationService academicCalculationService,
            ProfileService profileService
    ) {
        this.semesterService = semesterService;
        this.academicContextService = academicContextService;
        this.academicCalculationService = academicCalculationService;
        this.profileService = profileService;
    }

    @GetMapping
    public String listSemesters(
            @RequestParam(value = "level", required = false) Integer prefillLevel,
            @RequestParam(value = "semester", required = false) Integer prefillSemester,
            Model model
    ) {
        populateSharedModel(model, "Semester Results");
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        List<Semester> storedSemesters = semesterService.getSemestersForActiveProfile();
        Map<Long, SemesterCalculationSummary> semesterSummaryMap = new HashMap<>();
        for (Semester sem : storedSemesters) {
            SemesterCalculationSummary found = academicCalculationService.findSemesterSummary(summary, sem);
            if (found != null) {
                semesterSummaryMap.put(sem.getId(), found);
            }
        }

        model.addAttribute("summary", summary);
        model.addAttribute("storedSemesters", storedSemesters);
        model.addAttribute("semesterSummaryMap", semesterSummaryMap);
        model.addAttribute("prefillLevel", prefillLevel != null ? prefillLevel : 1);
        model.addAttribute("prefillSemester", prefillSemester != null ? prefillSemester : 1);
        model.addAttribute("publicationStatuses", PublicationStatus.values());
        return "semesters";
    }

    @PostMapping
    public String createSemester(
            @RequestParam("levelNumber") Integer levelNumber,
            @RequestParam("semesterNumber") Integer semesterNumber,
            @RequestParam("academicYear") Integer academicYear,
            @RequestParam(value = "programTitle", required = false) String programTitle,
            @RequestParam(value = "publicationStatus", defaultValue = "UNPUBLISHED") PublicationStatus publicationStatus,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Semester created = semesterService.createSemester(
                    levelNumber, semesterNumber, academicYear, programTitle, publicationStatus
            );
            redirectAttributes.addFlashAttribute("semesterSuccess",
                    "Created " + created.getSemesterKey() + ".");
            return "redirect:/semesters/" + created.getId();
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("semesterError", ex.getMessage());
            return "redirect:/semesters";
        }
    }

    @GetMapping("/{id}")
    public String semesterDetails(@PathVariable Long id, Model model) {
        populateSharedModel(model, "Semester Transcript");
        Semester semester = semesterService.getSemesterForActiveProfile(id);
        OverallAcademicSummary overall = academicCalculationService.calculateForActiveProfile();
        SemesterCalculationSummary semesterSummary = academicCalculationService.findSemesterSummary(overall, semester);
        Map<Long, CourseEvaluationResult> evaluationMap = new HashMap<>();
        if (semesterSummary != null && semesterSummary.courseEvaluations() != null) {
            for (CourseEvaluationResult eval : semesterSummary.courseEvaluations()) {
                if (eval.course() != null && eval.course().courseId() != null) {
                    evaluationMap.put(eval.course().courseId(), eval);
                }
            }
        }

        Map<Long, List<ExamAttemptRecord>> examHistoryMap = new HashMap<>();
        if (semester.getCourses() != null) {
            for (Course c : semester.getCourses()) {
                examHistoryMap.put(c.getId(), semesterService.parseExamHistory(c));
            }
        }

        model.addAttribute("semester", semester);
        model.addAttribute("overall", overall);
        model.addAttribute("semesterSummary", semesterSummary);
        model.addAttribute("evaluationMap", evaluationMap);
        model.addAttribute("examHistoryMap", examHistoryMap);
        model.addAttribute("availableGrades", academicContextService.getGradingScale());
        model.addAttribute("courseTypes", CourseType.values());
        model.addAttribute("repeatStatuses", RepeatStatus.values());
        model.addAttribute("examTypes", ExamType.values());
        model.addAttribute("publicationStatuses", PublicationStatus.values());
        return "semester-details";
    }

    @PostMapping("/{id}/delete")
    public String deleteSemester(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        semesterService.deleteSemester(id);
        redirectAttributes.addFlashAttribute("semesterSuccess", "Semester deleted.");
        return "redirect:/semesters";
    }

    @PostMapping("/{id}/courses/add")
    public String addCourse(
            @PathVariable Long id,
            @RequestParam("courseCode") String courseCode,
            @RequestParam("courseName") String courseName,
            @RequestParam("credit") BigDecimal credit,
            @RequestParam("courseType") CourseType courseType,
            @RequestParam("repeatStatus") RepeatStatus repeatStatus,
            @RequestParam("publicationStatus") PublicationStatus publicationStatus,
            @RequestParam(value = "letterGrade", required = false) String letterGrade,
            RedirectAttributes redirectAttributes
    ) {
        try {
            semesterService.addCourseToSemester(
                    id, courseCode, courseName, credit, courseType, repeatStatus, publicationStatus, letterGrade
            );
            redirectAttributes.addFlashAttribute("courseSuccess", "Course added and CGPA recalculated.");
        } catch (MyInfoParseException ex) {
            redirectAttributes.addFlashAttribute("courseError", String.join(" ", ex.getParseErrors()));
        }
        return "redirect:/semesters/" + id;
    }

    @PostMapping("/{id}/courses/{courseId}/edit")
    public String editCourse(
            @PathVariable Long id,
            @PathVariable Long courseId,
            @RequestParam("courseCode") String courseCode,
            @RequestParam("courseName") String courseName,
            @RequestParam("credit") BigDecimal credit,
            @RequestParam("courseType") CourseType courseType,
            @RequestParam("repeatStatus") RepeatStatus repeatStatus,
            @RequestParam("publicationStatus") PublicationStatus publicationStatus,
            @RequestParam(value = "letterGrade", required = false) String letterGrade,
            RedirectAttributes redirectAttributes
    ) {
        try {
            semesterService.updateCourse(
                    id, courseId, courseCode, courseName, credit, courseType, repeatStatus, publicationStatus, letterGrade
            );
            redirectAttributes.addFlashAttribute("courseSuccess", "Course updated and CGPA recalculated.");
        } catch (MyInfoParseException ex) {
            redirectAttributes.addFlashAttribute("courseError", String.join(" ", ex.getParseErrors()));
        }
        return "redirect:/semesters/" + id;
    }

    @PostMapping("/{id}/courses/{courseId}/delete")
    public String deleteCourse(
            @PathVariable Long id,
            @PathVariable Long courseId,
            RedirectAttributes redirectAttributes
    ) {
        semesterService.deleteCourse(id, courseId);
        redirectAttributes.addFlashAttribute("courseSuccess", "Course deleted and CGPA recalculated.");
        return "redirect:/semesters/" + id;
    }

    @PostMapping("/{id}/courses/{courseId}/toggle-include")
    public String toggleManualInclude(
            @PathVariable Long id,
            @PathVariable Long courseId,
            RedirectAttributes redirectAttributes
    ) {
        semesterService.toggleManualInclusion(id, courseId);
        redirectAttributes.addFlashAttribute("courseSuccess", "Manual CGPA inclusion updated.");
        return "redirect:/semesters/" + id;
    }

    @PostMapping("/{id}/courses/{courseId}/exam-result")
    public String recordExamResult(
            @PathVariable Long id,
            @PathVariable Long courseId,
            @RequestParam("examType") ExamType examType,
            @RequestParam(value = "reExamGrade", required = false) String reExamGrade,
            RedirectAttributes redirectAttributes
    ) {
        try {
            semesterService.recordImprovementOrRepeatResult(id, courseId, examType, reExamGrade);
            redirectAttributes.addFlashAttribute("courseSuccess", "Improvement / Repeat examination result updated and CGPA recalculated.");
        } catch (MyInfoParseException ex) {
            redirectAttributes.addFlashAttribute("courseError", String.join(" ", ex.getParseErrors()));
        }
        return "redirect:/semesters/" + id;
    }

    private void populateSharedModel(Model model, String breadcrumb) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", "semesters");
        model.addAttribute("breadcrumbLabel", breadcrumb);
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
    }
}
