package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    Optional<StudentProfile> findFirstByActiveProfileTrueOrderByIdAsc();

    List<StudentProfile> findAllByOrderByIdAsc();
}
