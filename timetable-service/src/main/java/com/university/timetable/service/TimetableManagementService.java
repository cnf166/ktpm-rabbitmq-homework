package com.university.timetable.service;

import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.entity.ProcessedNotification;
import com.university.timetable.entity.TimetableEntry;
import com.university.timetable.repository.ProcessedNotificationRepository;
import com.university.timetable.repository.TimetableEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintStream;
import java.time.Instant;
import java.util.List;

@Service
public class TimetableManagementService {

    private static final Logger log = LoggerFactory.getLogger(TimetableManagementService.class);

    private final ProcessedNotificationRepository processedNotificationRepository;
    private final TimetableEntryRepository timetableEntryRepository;
    private final PrintStream out;

    @Autowired
    public TimetableManagementService(ProcessedNotificationRepository processedNotificationRepository,
                                      TimetableEntryRepository timetableEntryRepository) {
        this(processedNotificationRepository, timetableEntryRepository, System.out);
    }

    TimetableManagementService(ProcessedNotificationRepository processedNotificationRepository,
                               TimetableEntryRepository timetableEntryRepository,
                               PrintStream out) {
        this.processedNotificationRepository = processedNotificationRepository;
        this.timetableEntryRepository = timetableEntryRepository;
        this.out = out;
    }

    @Transactional
    public boolean addCourse(CourseRegistrationEvent event) {
        validateEvent(event);

        if (processedNotificationRepository.existsById(event.notificationId())) {
            log.info("[TIMETABLE] Duplicate notification skipped: notificationId={}", event.notificationId());
            return false;
        }

        Instant now = Instant.now();
        try {
            processedNotificationRepository.saveAndFlush(new ProcessedNotification(event.notificationId(), now));
        } catch (DataIntegrityViolationException ex) {
            log.info("[TIMETABLE] Concurrent duplicate notification skipped: notificationId={}", event.notificationId());
            return false;
        }

        if (!timetableEntryRepository.existsByStudentIdAndCourseId(event.studentId(), event.courseId())) {
            timetableEntryRepository.saveAndFlush(
                    new TimetableEntry(event.studentId(), event.courseId(), event.credits(), now));
        } else {
            log.info("[TIMETABLE] Course {} already present for student {}, skipping duplicate course insert.",
                    event.courseId(), event.studentId());
        }

        List<TimetableEntry> courses = timetableEntryRepository.findByStudentIdOrderByAddedAtAscIdAsc(event.studentId());
        printTimetable(event.studentId(), courses);
        return true;
    }

    private void printTimetable(String studentId, List<TimetableEntry> courses) {
        StringBuilder sb = new StringBuilder();
        sb.append("[TIMETABLE] Student: ").append(studentId).append('\n');
        sb.append("Registered courses:\n");
        for (TimetableEntry entry : courses) {
            sb.append("- ")
                    .append(entry.getCourseId())
                    .append(" (")
                    .append(entry.getCredits())
                    .append(" credits)\n");
        }
        out.println(sb);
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
