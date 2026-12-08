package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.dto.TargetPlannerFormDto;
import com.hstu.smartcgpa.dto.TargetPlannerResultDto;
import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicCalculationService;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ProfileService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/planner")
public class TargetPlannerController {

    private final AcademicContextService academicContextService;
    private final AcademicCalculationService academicCalculationService;
    private final ProfileService profileService;

    public TargetPlannerController(
            AcademicContextService academicContextService,
            AcademicCalculationService academicCalculationService,
            ProfileService profileService
    ) {
        this.academicContextService = academicContextService;
        this.academicCalculationService = academicCalculationService;
        this.profileService = profileService;
    }

    @GetMapping
    public String showPlanner(Model model) {
        StudentProfile profile = populateSharedModel(model);
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        TargetPlannerFormDto form = academicCalculationService.buildDefaultTargetPlannerForm(profile, summary);
        TargetPlannerResultDto result = academicCalculationService.calculateTargetPlanner(form);

        model.addAttribute("summary", summary);
        model.addAttribute("plannerForm", form);
        model.addAttribute("plannerResult", result);
        return "target-planner";
    }

    @PostMapping
    public String calculatePlanner(
            @ModelAttribute("plannerForm") TargetPlannerFormDto form,
            Model model
    ) {
        populateSharedModel(model);
        OverallAcademicSummary summary = academicCalculationService.calculateForActiveProfile();
        TargetPlannerResultDto result = academicCalculationService.calculateTargetPlanner(form);

        model.addAttribute("summary", summary);
        model.addAttribute("plannerForm", form);
        model.addAttribute("plannerResult", result);
        return "target-planner";
    }

    @PostMapping("/save-target")
    public String saveTargetCgpa(
            @RequestParam("targetCgpa") BigDecimal targetCgpa,
            RedirectAttributes redirectAttributes
    ) {
        try {
            StudentProfile profile = academicContextService.getActiveProfile();
            profileService.updateTargetCgpa(profile.getId(), targetCgpa);
            redirectAttributes.addFlashAttribute("plannerSuccess",
                    "Target CGPA updated to " + targetCgpa + " for " + profile.getFullName() + ".");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("plannerError", ex.getMessage());
        }
        return "redirect:/planner";
    }

    private StudentProfile populateSharedModel(Model model) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", "planner");
        model.addAttribute("breadcrumbLabel", "Target CGPA Planner");
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
        return profile;
    }
}
