package com.hstu.smartcgpa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
@Table(name = "courses")
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Column
    private Integer serialNumber;

    @Size(max = 32)
    @Column(length = 32)
    private String externalRecordId;

    @NotBlank
    @Size(max = 32)
    @Column(nullable = false, length = 32)
    private String courseCode;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String courseName;

    @NotNull
    @DecimalMin("0.25")
    @DecimalMax("20.00")
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal credit;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourseType courseType = CourseType.THEORETICAL;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RepeatStatus repeatStatus = RepeatStatus.REGULAR;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExamType examType = ExamType.REGULAR;

    @Size(max = 8)
    @Column(length = 8)
    private String originalLetterGrade;

    @DecimalMin("0.00")
    @DecimalMax("4.00")
    @Column(precision = 4, scale = 2)
    private BigDecimal originalGradePoint;

    @Size(max = 8)
    @Column(length = 8)
    private String reExamLetterGrade;

    @DecimalMin("0.00")
    @DecimalMax("4.00")
    @Column(precision = 4, scale = 2)
    private BigDecimal reExamGradePoint;

    @Column(length = 4000)
    private String examHistoryJson;

    @Size(max = 8)
    @Column(length = 8)
    private String letterGrade;

    @DecimalMin("0.00")
    @DecimalMax("4.00")
    @Column(precision = 4, scale = 2)
    private BigDecimal gradePoint;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PublicationStatus publicationStatus = PublicationStatus.UNPUBLISHED;

    @Column(nullable = false)
    private boolean manuallyIncludedInCgpa = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.originalLetterGrade == null && this.letterGrade != null) {
            this.originalLetterGrade = this.letterGrade;
            this.originalGradePoint = this.gradePoint;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public boolean isPublishedWithGrade() {
        String effectiveLg = getEffectiveLetterGrade();
        BigDecimal effectiveGp = getEffectiveGradePoint();
        return publicationStatus == PublicationStatus.PUBLISHED
                && effectiveLg != null
                && !effectiveLg.isBlank()
                && effectiveGp != null;
    }

    public String getResolvedOriginalLetterGrade() {
        return (originalLetterGrade != null && !originalLetterGrade.isBlank()) ? originalLetterGrade : letterGrade;
    }

    public BigDecimal getResolvedOriginalGradePoint() {
        return originalGradePoint != null ? originalGradePoint : gradePoint;
    }

    public com.hstu.smartcgpa.calculator.CourseExamResolution resolveExam() {
        return com.hstu.smartcgpa.calculator.CourseExamResolution.resolve(
                getResolvedOriginalLetterGrade(),
                getResolvedOriginalGradePoint(),
                examType,
                reExamLetterGrade,
                reExamGradePoint
        );
    }

    public String getEffectiveLetterGrade() {
        return resolveExam().effectiveLetterGrade();
    }

    public BigDecimal getEffectiveGradePoint() {
        return resolveExam().effectiveGradePoint();
    }

    public ExamResultStatus getExamResultStatus() {
        return resolveExam().resultStatus();
    }

    public boolean isEligibleForImprovement() {
        return com.hstu.smartcgpa.calculator.CourseExamResolution.isEligibleForImprovement(
                getResolvedOriginalLetterGrade(),
                getResolvedOriginalGradePoint()
        );
    }

    public boolean isEligibleForRepeat() {
        return com.hstu.smartcgpa.calculator.CourseExamResolution.isEligibleForRepeat(
                getResolvedOriginalLetterGrade(),
                getResolvedOriginalGradePoint()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        this.semester = semester;
    }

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

    public ExamType getExamType() {
        return examType != null ? examType : ExamType.REGULAR;
    }

    public void setExamType(ExamType examType) {
        this.examType = examType != null ? examType : ExamType.REGULAR;
    }

    public String getOriginalLetterGrade() {
        return originalLetterGrade;
    }

    public void setOriginalLetterGrade(String originalLetterGrade) {
        this.originalLetterGrade = originalLetterGrade;
    }

    public BigDecimal getOriginalGradePoint() {
        return originalGradePoint;
    }

    public void setOriginalGradePoint(BigDecimal originalGradePoint) {
        this.originalGradePoint = originalGradePoint;
    }

    public String getReExamLetterGrade() {
        return reExamLetterGrade;
    }

    public void setReExamLetterGrade(String reExamLetterGrade) {
        this.reExamLetterGrade = reExamLetterGrade;
    }

    public BigDecimal getReExamGradePoint() {
        return reExamGradePoint;
    }

    public void setReExamGradePoint(BigDecimal reExamGradePoint) {
        this.reExamGradePoint = reExamGradePoint;
    }

    public String getExamHistoryJson() {
        return examHistoryJson;
    }

    public void setExamHistoryJson(String examHistoryJson) {
        this.examHistoryJson = examHistoryJson;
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

    public boolean isManuallyIncludedInCgpa() {
        return manuallyIncludedInCgpa;
    }

    public void setManuallyIncludedInCgpa(boolean manuallyIncludedInCgpa) {
        this.manuallyIncludedInCgpa = manuallyIncludedInCgpa;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
