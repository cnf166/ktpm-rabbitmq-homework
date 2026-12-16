package com.university.email.repository;

import com.university.email.entity.ProcessedNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedNotificationRepository extends JpaRepository<ProcessedNotification, String> {
}
