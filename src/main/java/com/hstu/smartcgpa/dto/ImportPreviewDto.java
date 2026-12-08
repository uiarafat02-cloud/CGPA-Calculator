package com.hstu.smartcgpa.dto;

import java.util.ArrayList;
import java.util.List;

public class ImportPreviewDto {

    private String fileName;
    private String fileType;
    private String fileSha256;
    private String detectedStudentName;
    private String detectedStudentId;
    private String detectedDepartment;
    private String detectedSession;
    private boolean duplicateFileDetected;
    private String duplicateWarning;
    private boolean overwriteExistingOnConfirm;
    private List<ParsedSemesterDto> semesters = new ArrayList<>();
    private List<String> validationErrors = new ArrayList<>();

    public int getTotalCoursesCount() {
        return semesters.stream().mapToInt(s -> s.getCourses().size()).sum();
    }

    public boolean hasErrors() {
        if (!validationErrors.isEmpty()) {
            return true;
        }
        return semesters.stream().anyMatch(s ->
                !s.getPanelErrors().isEmpty()
                        || s.getCourses().stream().anyMatch(c -> !c.getRowErrors().isEmpty())
        );
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getFileSha256() {
        return fileSha256;
    }

    public void setFileSha256(String fileSha256) {
        this.fileSha256 = fileSha256;
    }

    public String getDetectedStudentName() {
        return detectedStudentName;
    }

    public void setDetectedStudentName(String detectedStudentName) {
        this.detectedStudentName = detectedStudentName;
    }

    public String getDetectedStudentId() {
        return detectedStudentId;
    }

    public void setDetectedStudentId(String detectedStudentId) {
        this.detectedStudentId = detectedStudentId;
    }

    public String getDetectedDepartment() {
        return detectedDepartment;
    }

    public void setDetectedDepartment(String detectedDepartment) {
        this.detectedDepartment = detectedDepartment;
    }

    public String getDetectedSession() {
        return detectedSession;
    }

    public void setDetectedSession(String detectedSession) {
        this.detectedSession = detectedSession;
    }

    public boolean isDuplicateFileDetected() {
        return duplicateFileDetected;
    }

    public void setDuplicateFileDetected(boolean duplicateFileDetected) {
        this.duplicateFileDetected = duplicateFileDetected;
    }

    public String getDuplicateWarning() {
        return duplicateWarning;
    }

    public void setDuplicateWarning(String duplicateWarning) {
        this.duplicateWarning = duplicateWarning;
    }

    public boolean isOverwriteExistingOnConfirm() {
        return overwriteExistingOnConfirm;
    }

    public void setOverwriteExistingOnConfirm(boolean overwriteExistingOnConfirm) {
        this.overwriteExistingOnConfirm = overwriteExistingOnConfirm;
    }

    public List<ParsedSemesterDto> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<ParsedSemesterDto> semesters) {
        this.semesters = semesters;
    }

    public List<String> getValidationErrors() {
        return validationErrors;
    }

    public void setValidationErrors(List<String> validationErrors) {
        this.validationErrors = validationErrors;
    }
}
