package com.university.timetable.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "processed_notifications")
public class ProcessedNotification {

    @Id
    @Column(name = "notification_id", nullable = false, length = 64)
    private String notificationId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedNotification() {
    }

    public ProcessedNotification(String notificationId, Instant processedAt) {
        this.notificationId = notificationId;
        this.processedAt = processedAt;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
