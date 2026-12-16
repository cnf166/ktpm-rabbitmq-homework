package com.university.email.service;

import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.repository.ProcessedNotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EmailIdempotencyRepositoryTest {

    @Autowired
    private ProcessedNotificationRepository repository;

    @Test
    void duplicateNotificationIdIsProcessedOnlyOnceAgainstDatabase() {
        EmailNotificationService service = new EmailNotificationService(repository);
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-db-1", "SV001", "INT3306", 3);

        boolean first = service.handleRegistrationEvent(event);
        boolean second = service.handleRegistrationEvent(event);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(repository.count()).isEqualTo(1);
    }
}
