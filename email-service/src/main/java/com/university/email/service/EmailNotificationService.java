package com.university.email.service;

import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.entity.ProcessedNotification;
import com.university.email.repository.ProcessedNotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintStream;
import java.time.Instant;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final ProcessedNotificationRepository processedNotificationRepository;
    private final PrintStream out;

    @Autowired
    public EmailNotificationService(ProcessedNotificationRepository processedNotificationRepository) {
        this(processedNotificationRepository, System.out);
    }

    EmailNotificationService(ProcessedNotificationRepository processedNotificationRepository, PrintStream out) {
        this.processedNotificationRepository = processedNotificationRepository;
        this.out = out;
    }

    @Transactional
    public boolean handleRegistrationEvent(CourseRegistrationEvent event) {
        validateEvent(event);

        if (processedNotificationRepository.existsById(event.notificationId())) {
            log.info("[EMAIL] Duplicate notification skipped: notificationId={}", event.notificationId());
            return false;
        }

        try {
            processedNotificationRepository.saveAndFlush(
                    new ProcessedNotification(event.notificationId(), Instant.now()));
        } catch (DataIntegrityViolationException ex) {
            log.info("[EMAIL] Concurrent duplicate notification skipped: notificationId={}", event.notificationId());
            return false;
        }

        String formattedMessage = """
                [EMAIL] Đã gửi email cho %s
                Course: %s
                Credits: %d
                Notification ID: %s
                """.formatted(
                event.studentId(),
                event.courseId(),
                event.credits(),
                event.notificationId()
        );
        out.println(formattedMessage);
        return true;
    }

    private void validateEvent(CourseRegistrationEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Event payload must not be null");
        }
        if (event.notificationId() == null || event.notificationId().isBlank()) {
            throw new IllegalArgumentException("notificationId must not be blank");
        }
        if (event.studentId() == null || event.studentId().isBlank()) {
            throw new IllegalArgumentException("studentId must not be blank");
        }
        if (event.courseId() == null || event.courseId().isBlank()) {
            throw new IllegalArgumentException("courseId must not be blank");
        }
        if (event.credits() <= 0) {
            throw new IllegalArgumentException("credits must be positive");
        }
    }
}
