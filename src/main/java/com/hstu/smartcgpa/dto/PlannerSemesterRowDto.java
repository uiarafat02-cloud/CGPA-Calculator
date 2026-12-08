package com.hstu.smartcgpa.dto;

import java.math.BigDecimal;

public class PlannerSemesterRowDto {

    private String semesterLabel;
    private BigDecimal credits;
    private BigDecimal expectedSgpa;

    public PlannerSemesterRowDto() {
    }

    public PlannerSemesterRowDto(String semesterLabel, BigDecimal credits, BigDecimal expectedSgpa) {
        this.semesterLabel = semesterLabel;
        this.credits = credits;
        this.expectedSgpa = expectedSgpa;
    }

    public String getSemesterLabel() {
        return semesterLabel;
    }

    public void setSemesterLabel(String semesterLabel) {
        this.semesterLabel = semesterLabel;
    }

    public BigDecimal getCredits() {
        return credits;
    }

    public void setCredits(BigDecimal credits) {
        this.credits = credits;
    }

    public BigDecimal getExpectedSgpa() {
        return expectedSgpa;
    }

    public void setExpectedSgpa(BigDecimal expectedSgpa) {
        this.expectedSgpa = expectedSgpa;
    }
}
