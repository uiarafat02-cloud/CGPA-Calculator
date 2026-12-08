package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.RepeatPolicyConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RepeatPolicyConfigurationRepository extends JpaRepository<RepeatPolicyConfiguration, Long> {

    Optional<RepeatPolicyConfiguration> findByStudentProfileId(Long studentProfileId);
}
