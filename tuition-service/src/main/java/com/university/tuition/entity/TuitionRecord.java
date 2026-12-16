package com.university.tuition.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "tuition_records")
public class TuitionRecord {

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

    @Column(name = "price_per_credit", nullable = false)
    private long pricePerCredit;

    @Column(name = "total_amount", nullable = false)
    private long totalAmount;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    protected TuitionRecord() {
    }

    public TuitionRecord(String notificationId,
                         String studentId,
                         String courseId,
                         int credits,
                         long pricePerCredit,
                         long totalAmount,
                         Instant calculatedAt) {
        this.notificationId = notificationId;
        this.studentId = studentId;
        this.courseId = courseId;
        this.credits = credits;
        this.pricePerCredit = pricePerCredit;
        this.totalAmount = totalAmount;
        this.calculatedAt = calculatedAt;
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

    public long getPricePerCredit() {
        return pricePerCredit;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }
}
