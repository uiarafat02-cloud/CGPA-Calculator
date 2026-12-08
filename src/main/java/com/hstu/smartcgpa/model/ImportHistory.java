package com.hstu.smartcgpa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Entity
@Table(name = "import_history")
public class ImportHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id", nullable = false)
    private StudentProfile studentProfile;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String fileName;

    @NotBlank
    @Size(max = 24)
    @Column(nullable = false, length = 24)
    private String fileType;

    @NotBlank
    @Size(max = 64)
    @Column(nullable = false, length = 64)
    private String fileSha256;

    @Column(nullable = false)
    private int importedSemestersCount;

    @Column(nullable = false)
    private int importedCoursesCount;

    @Column(nullable = false)
    private boolean duplicateDetected;

    @Size(max = 500)
    @Column(length = 500)
    private String statusMessage;

    @Column(nullable = false, updatable = false)
    private Instant importedAt;

    @PrePersist
    protected void onCreate() {
        this.importedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public StudentProfile getStudentProfile() {
        return studentProfile;
    }

    public void setStudentProfile(StudentProfile studentProfile) {
        this.studentProfile = studentProfile;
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

    public int getImportedSemestersCount() {
        return importedSemestersCount;
    }

    public void setImportedSemestersCount(int importedSemestersCount) {
        this.importedSemestersCount = importedSemestersCount;
    }

    public int getImportedCoursesCount() {
        return importedCoursesCount;
    }

    public void setImportedCoursesCount(int importedCoursesCount) {
        this.importedCoursesCount = importedCoursesCount;
    }

    public boolean isDuplicateDetected() {
        return duplicateDetected;
    }

    public void setDuplicateDetected(boolean duplicateDetected) {
        this.duplicateDetected = duplicateDetected;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public void setStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    public Instant getImportedAt() {
        return importedAt;
    }
}
