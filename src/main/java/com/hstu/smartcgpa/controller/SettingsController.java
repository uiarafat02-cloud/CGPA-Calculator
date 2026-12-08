package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.AcademicContextService;
import com.hstu.smartcgpa.service.ProfileService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/settings")
public class SettingsController {

    private final AcademicContextService academicContextService;
    private final ProfileService profileService;

    public SettingsController(AcademicContextService academicContextService, ProfileService profileService) {
        this.academicContextService = academicContextService;
        this.profileService = profileService;
    }

    @GetMapping
    public String settingsPage(Model model) {
        StudentProfile profile = academicContextService.getActiveProfile();
        RepeatPolicyConfiguration repeatPolicy = academicContextService.getRepeatPolicy(profile.getId());
        model.addAttribute("activePage", "settings");
        model.addAttribute("breadcrumbLabel", "Settings & Policies");
        model.addAttribute("profile", profile);
        model.addAttribute("allProfiles", profileService.getAllProfiles());
        model.addAttribute("repeatPolicy", repeatPolicy);
        model.addAttribute("policyOptions", RepeatPolicyType.values());
        model.addAttribute("gradeConfigs", academicContextService.getGradingScale());
        return "settings";
    }

    @PostMapping("/profile/update")
    public String updateCurrentProfile(
            @RequestParam("fullName") String fullName,
            @RequestParam(value = "studentId", required = false) String studentId,
            @RequestParam("department") String department,
            @RequestParam(value = "faculty", required = false) String faculty,
            @RequestParam("academicSession") String academicSession,
            @RequestParam("totalProgramCredits") BigDecimal totalProgramCredits,
            @RequestParam("targetCgpa") BigDecimal targetCgpa,
            RedirectAttributes redirectAttributes
    ) {
        try {
            StudentProfile profile = academicContextService.getActiveProfile();
            profileService.updateActiveProfile(
                    profile.getId(), fullName, studentId, department, faculty,
                    academicSession, totalProgramCredits, targetCgpa
            );
            redirectAttributes.addFlashAttribute("settingsSuccess", "Student profile updated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("settingsError", ex.getMessage());
        }
        return "redirect:/settings";
    }

    @PostMapping("/profiles/create")
    public String createNewProfile(
            @RequestParam("fullName") String fullName,
            @RequestParam(value = "studentId", required = false) String studentId,
            @RequestParam("department") String department,
            @RequestParam(value = "faculty", required = false) String faculty,
            @RequestParam("academicSession") String academicSession,
            @RequestParam(value = "totalProgramCredits", defaultValue = "160.00") BigDecimal totalProgramCredits,
            @RequestParam(value = "targetCgpa", defaultValue = "3.50") BigDecimal targetCgpa,
            RedirectAttributes redirectAttributes
    ) {
        try {
            StudentProfile created = profileService.createProfile(
                    fullName, studentId, department, faculty, academicSession, totalProgramCredits, targetCgpa
            );
            redirectAttributes.addFlashAttribute("settingsSuccess",
                    "Created and switched to profile: " + created.getFullName() + " (" + created.getAcademicSession() + ").");
            return "redirect:/dashboard";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("settingsError", ex.getMessage());
            return "redirect:/settings";
        }
    }

    @PostMapping("/profiles/{id}/activate")
    public String activateProfile(
            @PathVariable Long id,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard") String redirectTo,
            RedirectAttributes redirectAttributes
    ) {
        profileService.switchActiveProfile(id);
        redirectAttributes.addFlashAttribute("settingsSuccess", "Switched active student profile.");
        String safeRedirect = (redirectTo.startsWith("/") && !redirectTo.startsWith("//")) ? redirectTo : "/dashboard";
        return "redirect:" + safeRedirect;
    }

    @PostMapping("/repeat-policy")
    public String updateRepeatPolicy(
            @RequestParam(value = "policyType", required = false) RepeatPolicyType policyType,
            RedirectAttributes redirectAttributes
    ) {
        StudentProfile profile = academicContextService.getActiveProfile();
        profileService.updateRepeatPolicy(profile.getId(), policyType);
        redirectAttributes.addFlashAttribute("settingsSuccess",
                "Repeat policy updated. Note: Repeat course calculation policy remains pending official HSTU curriculum verification.");
        return "redirect:/settings";
    }

    @PostMapping("/grades/{id}")
    public String updateGradeScale(
            @PathVariable Long id,
            @RequestParam("gradePoint") BigDecimal gradePoint,
            @RequestParam(value = "pendingVerification", defaultValue = "true") boolean pendingVerification,
            RedirectAttributes redirectAttributes
    ) {
        try {
            profileService.updateGradePoint(id, gradePoint, pendingVerification);
            redirectAttributes.addFlashAttribute("settingsSuccess", "Grading scale updated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("settingsError", ex.getMessage());
        }
        return "redirect:/settings";
    }
}
