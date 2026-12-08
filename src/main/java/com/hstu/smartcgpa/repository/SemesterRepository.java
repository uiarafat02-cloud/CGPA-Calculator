package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.Semester;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    List<Semester> findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(Long studentProfileId);

    Optional<Semester> findByStudentProfileIdAndLevelNumberAndSemesterNumberAndAcademicYear(
            Long studentProfileId,
            Integer levelNumber,
            Integer semesterNumber,
            Integer academicYear
    );
}
