package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findBySemesterIdOrderBySerialNumberAscIdAsc(Long semesterId);

    Optional<Course> findBySemesterIdAndCourseCodeIgnoreCase(Long semesterId, String courseCode);

    Optional<Course> findBySemesterStudentProfileIdAndExternalRecordId(Long studentProfileId, String externalRecordId);

    List<Course> findByLetterGradeIgnoreCase(String letterGrade);
}
