package com.university.timetable.repository;

import com.university.timetable.entity.TimetableEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TimetableEntryRepository extends JpaRepository<TimetableEntry, Long> {

    boolean existsByStudentIdAndCourseId(String studentId, String courseId);

    List<TimetableEntry> findByStudentIdOrderByAddedAtAscIdAsc(String studentId);
}
