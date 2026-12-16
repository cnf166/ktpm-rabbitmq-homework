package com.university.registration.messaging;

import com.university.registration.dto.CourseRegistrationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class RegistrationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RegistrationEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final long confirmTimeoutSeconds;

    public RegistrationEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange}") String exchangeName,
            @Value("${app.rabbitmq.confirm-timeout-seconds:5}") long confirmTimeoutSeconds) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.confirmTimeoutSeconds = confirmTimeoutSeconds;
    }

    public void publish(CourseRegistrationEvent event) {
        CorrelationData correlationData = new CorrelationData(event.notificationId());

        MessagePostProcessor persistentPostProcessor = message -> {
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            message.getMessageProperties().setMessageId(event.notificationId());
            return message;
        };

        rabbitTemplate.convertAndSend(exchangeName, "", event, persistentPostProcessor, correlationData);

        awaitBrokerConfirmation(correlationData, event.notificationId());

        log.info("[REGISTRATION] Published event to exchange '{}' -> notificationId={}, studentId={}, courseId={}, credits={}",
                exchangeName, event.notificationId(), event.studentId(), event.courseId(), event.credits());
    }

    private void awaitBrokerConfirmation(CorrelationData correlationData, String notificationId) {
        try {
            CorrelationData.Confirm confirm = correlationData.getFuture()
                    .get(confirmTimeoutSeconds, TimeUnit.SECONDS);
            if (confirm != null && !confirm.ack()) {
                throw new IllegalStateException(
                        "RabbitMQ broker rejected registration event " + notificationId + ": " + confirm.reason());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while awaiting RabbitMQ confirmation for " + notificationId, ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new IllegalStateException("Failed to receive RabbitMQ confirmation for " + notificationId, ex);
        }
    }
}
