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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Entity
@Table(name = "repeat_policy_configurations")
public class RepeatPolicyConfiguration {

    public static final String DEFAULT_WARNING_MESSAGE =
            "Repeat course calculation policy is not yet verified against the official HSTU curriculum.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id", nullable = false, unique = true)
    private StudentProfile studentProfile;

    /**
     * Kept null until the student explicitly selects a policy, ensuring we never
     * silently claim an official HSTU policy without verification.
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private RepeatPolicyType policyType;

    @Column(nullable = false)
    private boolean officialPolicyVerified = false;

    @Size(max = 500)
    @Column(nullable = false, length = 500)
    private String warningMessage = DEFAULT_WARNING_MESSAGE;

    @Column(nullable = false)
    private Instant updatedAt;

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

    public StudentProfile getStudentProfile() {
        return studentProfile;
    }

    public void setStudentProfile(StudentProfile studentProfile) {
        this.studentProfile = studentProfile;
    }

    public RepeatPolicyType getPolicyType() {
        return policyType;
    }

    public void setPolicyType(RepeatPolicyType policyType) {
        this.policyType = policyType;
    }

    public boolean isOfficialPolicyVerified() {
        return officialPolicyVerified;
    }

    public void setOfficialPolicyVerified(boolean officialPolicyVerified) {
        this.officialPolicyVerified = officialPolicyVerified;
    }

    public String getWarningMessage() {
        return warningMessage;
    }

    public void setWarningMessage(String warningMessage) {
        this.warningMessage = warningMessage;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
