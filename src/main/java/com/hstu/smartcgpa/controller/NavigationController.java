package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicCalculationService;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ProfileService;
import com.hstu.smartcgpa.service.SemesterService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class NavigationController {

    private final AcademicContextService academicContextService;
    private final AcademicCalculationService academicCalculationService;
    private final SemesterService semesterService;
    private final ProfileService profileService;

    public NavigationController(
            AcademicContextService academicContextService,
            AcademicCalculationService academicCalculationService,
            SemesterService semesterService,
            ProfileService profileService
    ) {
        this.academicContextService = academicContextService;
        this.academicCalculationService = academicCalculationService;
        this.semesterService = semesterService;
        this.profileService = profileService;
    }

    @GetMapping({"/", "/home"})
    public String home(Model model) {
        populateSharedModel(model, "home", "Student Information");
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        List<Semester> storedSemesters = semesterService.getSemestersForActiveProfile();

        model.addAttribute("summary", summary);
        model.addAttribute("semestersCount", storedSemesters != null ? storedSemesters.size() : 0);
        return "home";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        StudentProfile profile = populateSharedModel(model, "dashboard", "Academic Dashboard");
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        List<Semester> storedSemesters = semesterService.getSemestersForActiveProfile();

        model.addAttribute("summary", summary);
        model.addAttribute("semesterCards", academicCalculationService.buildEightSemesterCards(storedSemesters, summary));
        model.addAttribute("chartData", academicCalculationService.buildChartData(profile, summary));
        return "dashboard";
    }

    @GetMapping("/help")
    public String help(Model model) {
        populateSharedModel(model, "help", "Help & User Guide");
        return "help";
    }

    @GetMapping("/rules")
    public String rules(Model model) {
        populateSharedModel(model, "rules", "Conditions & Rules");
        return "rules";
    }

    private StudentProfile populateSharedModel(Model model, String activePage, String breadcrumbLabel) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", activePage);
        model.addAttribute("breadcrumbLabel", breadcrumbLabel);
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
        return profile;
    }
}
