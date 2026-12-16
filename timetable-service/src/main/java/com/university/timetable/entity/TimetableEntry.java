package com.university.timetable.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "timetable_entries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_timetable_student_course",
                columnNames = {"student_id", "course_id"}
        )
)
public class TimetableEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, length = 64)
    private String studentId;

    @Column(name = "course_id", nullable = false, length = 64)
    private String courseId;

    @Column(nullable = false)
    private int credits;

    @Column(name = "added_at", nullable = false)
    private Instant addedAt;

    protected TimetableEntry() {
    }

    public TimetableEntry(String studentId, String courseId, int credits, Instant addedAt) {
        this.studentId = studentId;
        this.courseId = courseId;
        this.credits = credits;
        this.addedAt = addedAt;
    }

    public Long getId() {
        return id;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getCourseId() {
        return courseId;
    }

    public int getCredits() {
        return credits;
    }

    public Instant getAddedAt() {
        return addedAt;
    }
}
