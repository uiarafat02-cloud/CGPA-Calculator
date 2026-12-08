package com.hstu.smartcgpa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "grade_configurations")
public class GradeConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 8)
    @Column(nullable = false, unique = true, length = 8)
    private String letterGrade;

    @NotNull
    @DecimalMin("0.00")
    @DecimalMax("4.00")
    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal gradePoint;

    @Column(nullable = false)
    private Integer displayOrder;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean pendingVerification = true;

    @Size(max = 255)
    @Column(length = 255)
    private String curriculumNote = "Pending verification for your specific HSTU curriculum.";

    @Column(nullable = false)
    private Instant updatedAt;

    public GradeConfiguration() {
    }

    public GradeConfiguration(String letterGrade, BigDecimal gradePoint, Integer displayOrder) {
        this.letterGrade = letterGrade;
        this.gradePoint = gradePoint;
        this.displayOrder = displayOrder;
        this.active = true;
        this.pendingVerification = true;
    }

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isPendingVerification() {
        return pendingVerification;
    }

    public void setPendingVerification(boolean pendingVerification) {
        this.pendingVerification = pendingVerification;
    }

    public String getCurriculumNote() {
        return curriculumNote;
    }

    public void setCurriculumNote(String curriculumNote) {
        this.curriculumNote = curriculumNote;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
