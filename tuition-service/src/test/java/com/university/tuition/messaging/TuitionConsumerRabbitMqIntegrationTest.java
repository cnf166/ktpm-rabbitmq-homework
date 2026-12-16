package com.university.tuition.messaging;

import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.repository.ProcessedNotificationRepository;
import com.university.tuition.repository.TuitionRecordRepository;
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
        "app.tuition.price-per-credit=500000",
        "app.rabbitmq.retry.max-attempts=2",
        "app.rabbitmq.retry.backoff-ms=10"
})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class TuitionConsumerRabbitMqIntegrationTest {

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
    private TuitionRecordRepository tuitionRepository;

    @BeforeEach
    void cleanState() {
        tuitionRepository.deleteAll();
        processedRepository.deleteAll();
        amqpAdmin.purgeQueue("tuition.registration.dlq", true);
    }

    @Test
    void calculatesTuitionOnceForDuplicateDeliveredEvents() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-tuition-1", "SV001", "INT3306", 3);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", event);
        rabbitTemplate.convertAndSend("registration.events.exchange", "", event);

        waitUntil(() -> processedRepository.existsById("notif-tuition-1"), Duration.ofSeconds(5));
        Thread.sleep(300);

        assertThat(tuitionRepository.count()).isEqualTo(1);
        assertThat(tuitionRepository.sumTotalAmountByStudentId("SV001")).isEqualTo(1_500_000L);
    }

    @Test
    void invalidEventIsRoutedToTuitionDeadLetterQueue() {
        CourseRegistrationEvent invalid = new CourseRegistrationEvent("notif-tuition-bad", "SV001", "INT3306", -1);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", invalid);

        Message deadLettered = rabbitTemplate.receive("tuition.registration.dlq", 5_000);
        assertThat(deadLettered).isNotNull();
        assertThat(tuitionRepository.count()).isZero();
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
