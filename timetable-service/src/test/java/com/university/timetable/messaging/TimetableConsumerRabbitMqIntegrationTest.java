package com.university.timetable.messaging;

import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.repository.ProcessedNotificationRepository;
import com.university.timetable.repository.TimetableEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.rabbitmq.retry.max-attempts=2",
        "app.rabbitmq.retry.backoff-ms=10"
})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class TimetableConsumerRabbitMqIntegrationTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMQContainer = new RabbitMQContainer("rabbitmq:4.0-management-alpine");

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private ProcessedNotificationRepository processedRepository;

    @Autowired
    private TimetableEntryRepository timetableRepository;

    @BeforeEach
    void cleanState() {
        timetableRepository.deleteAll();
        processedRepository.deleteAll();
        amqpAdmin.purgeQueue("timetable.registration.dlq", true);
    }

    @Test
    void tracksMultipleCoursesAndDeduplicatesRepeatedNotificationId() throws Exception {
        CourseRegistrationEvent event1 = new CourseRegistrationEvent("notif-tt-1", "SV001", "INT3306", 3);
        CourseRegistrationEvent event2 = new CourseRegistrationEvent("notif-tt-2", "SV001", "INT3401", 3);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", event1);
        rabbitTemplate.convertAndSend("registration.events.exchange", "", event1);
        rabbitTemplate.convertAndSend("registration.events.exchange", "", event2);

        waitUntil(() -> timetableRepository.findByStudentIdOrderByAddedAtAscIdAsc("SV001").size() == 2,
                Duration.ofSeconds(5));
        Thread.sleep(300);

        assertThat(timetableRepository.findByStudentIdOrderByAddedAtAscIdAsc("SV001")).hasSize(2);
        assertThat(processedRepository.count()).isEqualTo(2);
    }

    @Test
    void invalidEventIsRoutedToTimetableDeadLetterQueue() {
        CourseRegistrationEvent invalid = new CourseRegistrationEvent("notif-tt-bad", "SV001", "", 3);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", invalid);

        Message deadLettered = rabbitTemplate.receive("timetable.registration.dlq", 5_000);
        assertThat(deadLettered).isNotNull();
        assertThat(timetableRepository.count()).isZero();
    }

    private void waitUntil(java.util.function.BooleanSupplier condition, Duration timeout) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }
}
