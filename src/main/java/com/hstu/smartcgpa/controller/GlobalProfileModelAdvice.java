package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.calculator.OverallAcademicSummary;
import com.hstu.smartcgpa.service.AcademicCalculationService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalProfileModelAdvice {

    private final AcademicCalculationService academicCalculationService;

    public GlobalProfileModelAdvice(AcademicCalculationService academicCalculationService) {
        this.academicCalculationService = academicCalculationService;
    }

    @ModelAttribute("sidebarSummary")
    public OverallAcademicSummary populateSidebarSummary() {
        return academicCalculationService.calculateForActiveProfile();
    }
}
