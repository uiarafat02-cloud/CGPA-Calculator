package com.hstu.smartcgpa.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 120)
    @Column(nullable = false, length = 120)
    private String fullName = "HSTU Student";

    @Size(max = 32)
    @Column(length = 32)
    private String studentId;

    @NotBlank
    @Size(max = 120)
    @Column(nullable = false, length = 120)
    private String department = "Not Set";

    @Size(max = 120)
    @Column(length = 120)
    private String faculty;

    @NotBlank
    @Size(max = 40)
    @Column(nullable = false, length = 40)
    private String academicSession = "Not Set";

    @DecimalMin("1.00")
    @DecimalMax("300.00")
    @Column(precision = 6, scale = 2)
    private BigDecimal totalProgramCredits = new BigDecimal("160.00");

    @DecimalMin("0.00")
    @DecimalMax("4.00")
    @Column(precision = 4, scale = 2)
    private BigDecimal targetCgpa = new BigDecimal("3.50");

    @Column(nullable = false, length = 8)
    private String preferredLanguage = "en";

    @Column(nullable = false, length = 16)
    private String themePreference = "light";

    @Column(nullable = false)
    private boolean activeProfile = true;

    @OneToMany(mappedBy = "studentProfile", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Semester> semesters = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getFaculty() {
        return faculty;
    }

    public void setFaculty(String faculty) {
        this.faculty = faculty;
    }

    public String getAcademicSession() {
        return academicSession;
    }

    public void setAcademicSession(String academicSession) {
        this.academicSession = academicSession;
    }

    public BigDecimal getTotalProgramCredits() {
        return totalProgramCredits;
    }

    public void setTotalProgramCredits(BigDecimal totalProgramCredits) {
        this.totalProgramCredits = totalProgramCredits;
    }

    public BigDecimal getTargetCgpa() {
        return targetCgpa;
    }

    public void setTargetCgpa(BigDecimal targetCgpa) {
        this.targetCgpa = targetCgpa;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }

    public String getThemePreference() {
        return themePreference;
    }

    public void setThemePreference(String themePreference) {
        this.themePreference = themePreference;
    }

    public boolean isActiveProfile() {
        return activeProfile;
    }

    public void setActiveProfile(boolean activeProfile) {
        this.activeProfile = activeProfile;
    }

    public List<Semester> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<Semester> semesters) {
        this.semesters = semesters;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
