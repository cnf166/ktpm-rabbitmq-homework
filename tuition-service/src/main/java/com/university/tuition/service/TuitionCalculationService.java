package com.university.tuition.service;

import com.university.tuition.config.TuitionProperties;
import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.entity.ProcessedNotification;
import com.university.tuition.entity.TuitionRecord;
import com.university.tuition.repository.ProcessedNotificationRepository;
import com.university.tuition.repository.TuitionRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintStream;
import java.time.Instant;
import java.util.Optional;

@Service
public class TuitionCalculationService {

    private static final Logger log = LoggerFactory.getLogger(TuitionCalculationService.class);

    private final ProcessedNotificationRepository processedNotificationRepository;
    private final TuitionRecordRepository tuitionRecordRepository;
    private final TuitionProperties tuitionProperties;
    private final PrintStream out;

    @Autowired
    public TuitionCalculationService(ProcessedNotificationRepository processedNotificationRepository,
                                     TuitionRecordRepository tuitionRecordRepository,
                                     TuitionProperties tuitionProperties) {
        this(processedNotificationRepository, tuitionRecordRepository, tuitionProperties, System.out);
    }

    TuitionCalculationService(ProcessedNotificationRepository processedNotificationRepository,
                              TuitionRecordRepository tuitionRecordRepository,
                              TuitionProperties tuitionProperties,
                              PrintStream out) {
        this.processedNotificationRepository = processedNotificationRepository;
        this.tuitionRecordRepository = tuitionRecordRepository;
        this.tuitionProperties = tuitionProperties;
        this.out = out;
    }

    @Transactional
    public Optional<TuitionRecord> calculateAndRecord(CourseRegistrationEvent event) {
        validateEvent(event);

        if (processedNotificationRepository.existsById(event.notificationId())) {
            log.info("[TUITION] Duplicate notification skipped: notificationId={}", event.notificationId());
            return Optional.empty();
        }

        Instant now = Instant.now();
        try {
            processedNotificationRepository.saveAndFlush(new ProcessedNotification(event.notificationId(), now));
        } catch (DataIntegrityViolationException ex) {
            log.info("[TUITION] Concurrent duplicate notification skipped: notificationId={}", event.notificationId());
            return Optional.empty();
        }

        long pricePerCredit = tuitionProperties.getPricePerCredit();
        long courseTuition = Math.multiplyExact((long) event.credits(), pricePerCredit);

        TuitionRecord saved = tuitionRecordRepository.saveAndFlush(new TuitionRecord(
                event.notificationId(),
                event.studentId(),
                event.courseId(),
                event.credits(),
                pricePerCredit,
                courseTuition,
                now
        ));

        long cumulativeTotal = tuitionRecordRepository.sumTotalAmountByStudentId(event.studentId());
        String currency = tuitionProperties.getCurrency();

        String output = """
                [TUITION] Student: %s
                Course: %s
                Credits: %d
                Price per credit: %d %s
                Total: %d %s
                Cumulative student tuition: %d %s
                """.formatted(
                event.studentId(),
                event.courseId(),
                event.credits(),
                pricePerCredit,
                currency,
                courseTuition,
                currency,
                cumulativeTotal,
                currency
        );
        out.println(output);

        return Optional.of(saved);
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
