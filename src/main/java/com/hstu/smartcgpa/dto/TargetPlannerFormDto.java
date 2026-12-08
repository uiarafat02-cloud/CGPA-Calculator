package com.hstu.smartcgpa.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class TargetPlannerFormDto {

    private BigDecimal currentCompletedCredits;
    private BigDecimal currentQualityPoints;
    private BigDecimal targetCgpa;
    private BigDecimal customTotalRemainingCredits;
    private boolean useCustomSemesterCredits = true;
    private List<PlannerSemesterRowDto> futureSemesters = new ArrayList<>();

    public BigDecimal getCurrentCompletedCredits() {
        return currentCompletedCredits;
    }

    public void setCurrentCompletedCredits(BigDecimal currentCompletedCredits) {
        this.currentCompletedCredits = currentCompletedCredits;
    }

    public BigDecimal getCurrentQualityPoints() {
        return currentQualityPoints;
    }

    public void setCurrentQualityPoints(BigDecimal currentQualityPoints) {
        this.currentQualityPoints = currentQualityPoints;
    }

    public BigDecimal getTargetCgpa() {
        return targetCgpa;
    }

    public void setTargetCgpa(BigDecimal targetCgpa) {
        this.targetCgpa = targetCgpa;
    }

    public BigDecimal getCustomTotalRemainingCredits() {
        return customTotalRemainingCredits;
    }

    public void setCustomTotalRemainingCredits(BigDecimal customTotalRemainingCredits) {
        this.customTotalRemainingCredits = customTotalRemainingCredits;
    }

    public boolean isUseCustomSemesterCredits() {
        return useCustomSemesterCredits;
    }

    public void setUseCustomSemesterCredits(boolean useCustomSemesterCredits) {
        this.useCustomSemesterCredits = useCustomSemesterCredits;
    }

    public List<PlannerSemesterRowDto> getFutureSemesters() {
        return futureSemesters;
    }

    public void setFutureSemesters(List<PlannerSemesterRowDto> futureSemesters) {
        this.futureSemesters = futureSemesters;
    }
}
