package com.university.registration.messaging;

import com.university.registration.dto.CourseRegistrationEvent;
import com.university.registration.dto.CreateRegistrationRequest;
import com.university.registration.dto.RegistrationResponse;
import com.university.registration.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class RegistrationFanoutIntegrationTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMQContainer = new RabbitMQContainer("rabbitmq:4.0-management-alpine");

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private FanoutExchange registrationEventsExchange;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void singleRegistrationEventIsDeliveredToAllThreeConsumerQueues() {
        Queue emailQueue = QueueBuilder.durable("email.registration.queue").build();
        Queue tuitionQueue = QueueBuilder.durable("tuition.registration.queue").build();
        Queue timetableQueue = QueueBuilder.durable("timetable.registration.queue").build();

        amqpAdmin.declareExchange(registrationEventsExchange);
        for (Queue queue : new Queue[]{emailQueue, tuitionQueue, timetableQueue}) {
            amqpAdmin.declareQueue(queue);
            amqpAdmin.declareBinding(BindingBuilder.bind(queue).to(registrationEventsExchange));
            amqpAdmin.purgeQueue(queue.getName(), true);
        }

        RegistrationResponse response = registrationService.register(
                new CreateRegistrationRequest("SV001", "INT3306", 3));

        for (String queueName : new String[]{
                "email.registration.queue",
                "tuition.registration.queue",
                "timetable.registration.queue"}) {
            Message rawMessage = rabbitTemplate.receive(queueName, 5_000);
            assertThat(rawMessage)
                    .as("Message delivered to %s", queueName)
                    .isNotNull();
            assertThat(rawMessage.getMessageProperties().getReceivedDeliveryMode())
                    .isEqualTo(MessageDeliveryMode.PERSISTENT);

            CourseRegistrationEvent event = jsonMapper.readValue(
                    rawMessage.getBody(), CourseRegistrationEvent.class);
            assertThat(event.notificationId()).isEqualTo(response.notificationId());
            assertThat(event.studentId()).isEqualTo("SV001");
            assertThat(event.courseId()).isEqualTo("INT3306");
            assertThat(event.credits()).isEqualTo(3);
        }
    }
}
