package com.university.registration.repository;

import com.university.registration.entity.CourseRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRegistrationRepository extends JpaRepository<CourseRegistration, Long> {

    boolean existsByStudentIdAndCourseId(String studentId, String courseId);

    List<CourseRegistration> findByStudentIdOrderByRegisteredAtAsc(String studentId);

    List<CourseRegistration> findAllByOrderByRegisteredAtAsc();
}
