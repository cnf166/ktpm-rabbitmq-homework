package com.university.registration.service;

import com.university.registration.dto.CourseRegistrationEvent;
import com.university.registration.dto.CreateRegistrationRequest;
import com.university.registration.dto.RegistrationResponse;
import com.university.registration.entity.CourseRegistration;
import com.university.registration.messaging.RegistrationEventPublisher;
import com.university.registration.repository.CourseRegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RegistrationService {

    private final CourseRegistrationRepository repository;
    private final RegistrationEventPublisher eventPublisher;

    public RegistrationService(CourseRegistrationRepository repository,
                               RegistrationEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RegistrationResponse register(CreateRegistrationRequest request) {
        String studentId = request.studentId().trim();
        String courseId = request.courseId().trim();
        int credits = request.credits();

        if (repository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new DuplicateRegistrationException(studentId, courseId);
        }

        String notificationId = UUID.randomUUID().toString();
        CourseRegistration saved = repository.save(new CourseRegistration(
                notificationId,
                studentId,
                courseId,
                credits,
                Instant.now()
        ));

        CourseRegistrationEvent event = new CourseRegistrationEvent(
                saved.getNotificationId(),
                saved.getStudentId(),
                saved.getCourseId(),
                saved.getCredits()
        );
        eventPublisher.publish(event);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getRegistrations(String studentId) {
        List<CourseRegistration> records = (studentId != null && !studentId.isBlank())
                ? repository.findByStudentIdOrderByRegisteredAtAsc(studentId.trim())
                : repository.findAllByOrderByRegisteredAtAsc();
        return records.stream().map(this::toResponse).toList();
    }

    private RegistrationResponse toResponse(CourseRegistration entity) {
        return new RegistrationResponse(
                entity.getId(),
                entity.getNotificationId(),
                entity.getStudentId(),
                entity.getCourseId(),
                entity.getCredits(),
                entity.getRegisteredAt()
        );
    }
}
