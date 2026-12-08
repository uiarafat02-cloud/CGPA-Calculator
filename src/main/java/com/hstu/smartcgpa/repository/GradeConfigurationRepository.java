package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.GradeConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GradeConfigurationRepository extends JpaRepository<GradeConfiguration, Long> {

    List<GradeConfiguration> findAllByOrderByDisplayOrderAsc();

    List<GradeConfiguration> findByActiveTrueOrderByDisplayOrderAsc();

    Optional<GradeConfiguration> findByLetterGradeIgnoreCase(String letterGrade);
}
