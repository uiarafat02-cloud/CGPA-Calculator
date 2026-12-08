package com.hstu.smartcgpa.dto;

import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatPolicyType;
import com.hstu.smartcgpa.model.RepeatStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class BackupBundleDto {

    private String schemaVersion = "1.0";
    private Instant exportedAt;
    private ProfileSnapshot profile = new ProfileSnapshot();
    private RepeatPolicyType repeatPolicy;
    private List<SemesterSnapshot> semesters = new ArrayList<>();

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(String schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public Instant getExportedAt() {
        return exportedAt;
    }

    public void setExportedAt(Instant exportedAt) {
        this.exportedAt = exportedAt;
    }

    public ProfileSnapshot getProfile() {
        return profile;
    }

    public void setProfile(ProfileSnapshot profile) {
        this.profile = profile;
    }

    public RepeatPolicyType getRepeatPolicy() {
        return repeatPolicy;
    }

    public void setRepeatPolicy(RepeatPolicyType repeatPolicy) {
        this.repeatPolicy = repeatPolicy;
    }

    public List<SemesterSnapshot> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<SemesterSnapshot> semesters) {
        this.semesters = semesters;
    }

    public static class ProfileSnapshot {
        private String fullName;
        private String studentId;
        private String department;
        private String faculty;
        private String academicSession;
        private BigDecimal totalProgramCredits;
        private BigDecimal targetCgpa;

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
    }

    public static class SemesterSnapshot {
        private Integer levelNumber;
        private Integer semesterNumber;
        private Integer academicYear;
        private String programTitle;
        private PublicationStatus publicationStatus;
        private List<CourseSnapshot> courses = new ArrayList<>();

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

        public PublicationStatus getPublicationStatus() {
            return publicationStatus;
        }

        public void setPublicationStatus(PublicationStatus publicationStatus) {
            this.publicationStatus = publicationStatus;
        }

        public List<CourseSnapshot> getCourses() {
            return courses;
        }

        public void setCourses(List<CourseSnapshot> courses) {
            this.courses = courses;
        }
    }

    public static class CourseSnapshot {
        private Integer serialNumber;
        private String externalRecordId;
        private String courseCode;
        private String courseName;
        private BigDecimal credit;
        private CourseType courseType;
        private RepeatStatus repeatStatus;
        private String letterGrade;
        private BigDecimal gradePoint;
        private PublicationStatus publicationStatus;
        private boolean manuallyIncludedInCgpa = true;
        private com.hstu.smartcgpa.model.ExamType examType;
        private String originalLetterGrade;
        private BigDecimal originalGradePoint;
        private String reExamLetterGrade;
        private BigDecimal reExamGradePoint;
        private String examHistoryJson;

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

        public boolean isManuallyIncludedInCgpa() {
            return manuallyIncludedInCgpa;
        }

        public void setManuallyIncludedInCgpa(boolean manuallyIncludedInCgpa) {
            this.manuallyIncludedInCgpa = manuallyIncludedInCgpa;
        }

        public com.hstu.smartcgpa.model.ExamType getExamType() {
            return examType;
        }

        public void setExamType(com.hstu.smartcgpa.model.ExamType examType) {
            this.examType = examType;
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
    }
}
