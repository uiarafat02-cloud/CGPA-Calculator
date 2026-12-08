package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.dto.SimulationResultDto;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ProfileService;
import com.hstu.smartcgpa.service.SemesterService;
import com.hstu.smartcgpa.service.SimulatorService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/simulator")
public class SimulatorController {

    private final AcademicContextService academicContextService;
    private final ProfileService profileService;
    private final SemesterService semesterService;
    private final SimulatorService simulatorService;

    public SimulatorController(
            AcademicContextService academicContextService,
            ProfileService profileService,
            SemesterService semesterService,
            SimulatorService simulatorService
    ) {
        this.academicContextService = academicContextService;
        this.profileService = profileService;
        this.semesterService = semesterService;
        this.simulatorService = simulatorService;
    }

    @GetMapping
    public String showSimulator(Model model) {
        populateSharedModel(model);
        List<Semester> storedSemesters = semesterService.getSemestersForActiveProfile();
        SimulationResultDto simResult = simulatorService.simulateForActiveProfile(Map.of());

        model.addAttribute("storedSemesters", storedSemesters);
        model.addAttribute("simResult", simResult);
        model.addAttribute("availableGrades", academicContextService.getGradingScale());
        return "grade-simulator";
    }

    @PostMapping("/run")
    public String runSimulation(
            @RequestParam Map<String, String> allParams,
            Model model
    ) {
        populateSharedModel(model);
        Map<Long, String> submittedGrades = extractGradeParams(allParams);
        try {
            SimulationResultDto simResult = simulatorService.simulateForActiveProfile(submittedGrades);
            model.addAttribute("simResult", simResult);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("simulatorError", ex.getMessage());
            model.addAttribute("simResult", simulatorService.simulateForActiveProfile(Map.of()));
        }

        model.addAttribute("storedSemesters", semesterService.getSemestersForActiveProfile());
        model.addAttribute("availableGrades", academicContextService.getGradingScale());
        return "grade-simulator";
    }

    @PostMapping("/save")
    public String saveSimulatedGrades(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes
    ) {
        Map<Long, String> submittedGrades = extractGradeParams(allParams);
        try {
            int updated = simulatorService.saveSimulatedGradesToDatabase(submittedGrades);
            if (updated == 0) {
                redirectAttributes.addFlashAttribute("simulatorSuccess",
                        "No grade changes were detected to save.");
            } else {
                redirectAttributes.addFlashAttribute("simulatorSuccess",
                        "Saved " + updated + " simulated course grade(s) to permanent records.");
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("simulatorError", ex.getMessage());
        }
        return "redirect:/simulator";
    }

    private Map<Long, String> extractGradeParams(Map<String, String> allParams) {
        Map<Long, String> result = new HashMap<>();
        if (allParams == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : allParams.entrySet()) {
            String key = entry.getKey();
            if (key != null && key.startsWith("grade_")) {
                try {
                    Long courseId = Long.parseLong(key.substring("grade_".length()));
                    result.put(courseId, entry.getValue());
                } catch (NumberFormatException ignored) {
                    // Ignore malformed parameter keys
                }
            }
        }
        return result;
    }

    private void populateSharedModel(Model model) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", "simulator");
        model.addAttribute("breadcrumbLabel", "What-If Grade Simulator");
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
    }
}
