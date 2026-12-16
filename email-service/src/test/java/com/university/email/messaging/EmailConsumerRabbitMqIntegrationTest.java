package com.university.email.messaging;

import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.repository.ProcessedNotificationRepository;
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
class EmailConsumerRabbitMqIntegrationTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMQContainer = new RabbitMQContainer("rabbitmq:4.0-management-alpine");

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private ProcessedNotificationRepository repository;

    @BeforeEach
    void cleanState() {
        repository.deleteAll();
        amqpAdmin.purgeQueue("email.registration.dlq", true);
    }

    @Test
    void processesValidEventOnceEvenWhenDeliveredTwice() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-it-1", "SV001", "INT3306", 3);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", event);
        rabbitTemplate.convertAndSend("registration.events.exchange", "", event);

        waitUntil(() -> repository.existsById("notif-it-1"), Duration.ofSeconds(5));
        Thread.sleep(300);

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void invalidEventIsRoutedToDeadLetterQueueInsteadOfBeingLost() {
        CourseRegistrationEvent invalid = new CourseRegistrationEvent("notif-bad", "", "INT3306", 0);

        rabbitTemplate.convertAndSend("registration.events.exchange", "", invalid);

        Message deadLettered = rabbitTemplate.receive("email.registration.dlq", 5_000);
        assertThat(deadLettered).isNotNull();
        assertThat(repository.existsById("notif-bad")).isFalse();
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
