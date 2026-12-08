package com.hstu.smartcgpa.dto;

import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ParsedCourseDto {

    private Integer serialNumber;
    private String externalRecordId;
    private String courseCode;
    private String courseName;
    private BigDecimal credit;
    private CourseType courseType = CourseType.THEORETICAL;
    private RepeatStatus repeatStatus = RepeatStatus.REGULAR;
    private String letterGrade;
    private BigDecimal gradePoint;
    private PublicationStatus publicationStatus = PublicationStatus.UNPUBLISHED;
    private List<String> rowErrors = new ArrayList<>();

    public Integer getSerialNumber() {
        return serialNumber;
    }

    public void setSerialNumber(Integer serialNumber) {
        this.serialNumber = serialNumber;
    }

    public String getExternalRecordId() {
        return externalRecordId;
    }

    public void setExternalRecordId(String externalRecordId) {
        this.externalRecordId = externalRecordId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public void setCourseCode(String courseCode) {
        this.courseCode = courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public BigDecimal getCredit() {
        return credit;
    }

    public void setCredit(BigDecimal credit) {
        this.credit = credit;
    }

    public CourseType getCourseType() {
        return courseType;
    }

    public void setCourseType(CourseType courseType) {
        this.courseType = courseType;
    }

    public RepeatStatus getRepeatStatus() {
        return repeatStatus;
    }

    public void setRepeatStatus(RepeatStatus repeatStatus) {
        this.repeatStatus = repeatStatus;
    }

    public String getLetterGrade() {
        return letterGrade;
    }

    public void setLetterGrade(String letterGrade) {
        this.letterGrade = letterGrade;
    }

    public BigDecimal getGradePoint() {
        return gradePoint;
    }

    public void setGradePoint(BigDecimal gradePoint) {
        this.gradePoint = gradePoint;
    }

    public PublicationStatus getPublicationStatus() {
        return publicationStatus;
    }

    public void setPublicationStatus(PublicationStatus publicationStatus) {
        this.publicationStatus = publicationStatus;
    }

    public List<String> getRowErrors() {
        return rowErrors;
    }

    public void setRowErrors(List<String> rowErrors) {
        this.rowErrors = rowErrors;
    }
}
