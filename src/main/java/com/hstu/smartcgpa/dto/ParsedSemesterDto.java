package com.hstu.smartcgpa.dto;

import com.hstu.smartcgpa.model.PublicationStatus;

import java.util.ArrayList;
import java.util.List;

public class ParsedSemesterDto {

    private Integer levelNumber;
    private Integer semesterNumber;
    private Integer academicYear;
    private String programTitle;
    private String displayTitle;
    private PublicationStatus publicationStatus = PublicationStatus.UNPUBLISHED;
    private List<ParsedCourseDto> courses = new ArrayList<>();
    private List<String> panelErrors = new ArrayList<>();

    public String getCanonicalLabel() {
        if (levelNumber == null || semesterNumber == null) {
            return displayTitle != null ? displayTitle : "Unknown Semester";
        }
        String roman = semesterNumber == 2 ? "II" : "I";
        return "Level " + levelNumber + " Semester " + roman + (academicYear != null ? " (" + academicYear + ")" : "");
    }

    public Integer getLevelNumber() {
        return levelNumber;
    }

    public void setLevelNumber(Integer levelNumber) {
        this.levelNumber = levelNumber;
    }

    public Integer getSemesterNumber() {
        return semesterNumber;
    }

    public void setSemesterNumber(Integer semesterNumber) {
        this.semesterNumber = semesterNumber;
    }

    public Integer getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(Integer academicYear) {
        this.academicYear = academicYear;
    }

    public String getProgramTitle() {
        return programTitle;
    }

    public void setProgramTitle(String programTitle) {
        this.programTitle = programTitle;
    }

    public String getDisplayTitle() {
        return displayTitle;
    }

    public void setDisplayTitle(String displayTitle) {
        this.displayTitle = displayTitle;
    }

    public PublicationStatus getPublicationStatus() {
        return publicationStatus;
    }

    public void setPublicationStatus(PublicationStatus publicationStatus) {
        this.publicationStatus = publicationStatus;
    }

    public List<ParsedCourseDto> getCourses() {
        return courses;
    }

    public void setCourses(List<ParsedCourseDto> courses) {
        this.courses = courses;
    }

    public List<String> getPanelErrors() {
        return panelErrors;
    }

    public void setPanelErrors(List<String> panelErrors) {
        this.panelErrors = panelErrors;
    }
}
