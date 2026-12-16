package com.university.registration.entity;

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
        name = "course_registrations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_student_course",
                columnNames = {"student_id", "course_id"}
        )
)
public class CourseRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false, unique = true, length = 64)
    private String notificationId;

    @Column(name = "student_id", nullable = false, length = 64)
    private String studentId;

    @Column(name = "course_id", nullable = false, length = 64)
    private String courseId;

    @Column(nullable = false)
    private int credits;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    protected CourseRegistration() {
    }

    public CourseRegistration(String notificationId,
                              String studentId,
                              String courseId,
                              int credits,
                              Instant registeredAt) {
        this.notificationId = notificationId;
        this.studentId = studentId;
        this.courseId = courseId;
        this.credits = credits;
        this.registeredAt = registeredAt;
    }

    public Long getId() {
        return id;
    }

    public String getNotificationId() {
        return notificationId;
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

    public Instant getRegisteredAt() {
        return registeredAt;
    }
}
