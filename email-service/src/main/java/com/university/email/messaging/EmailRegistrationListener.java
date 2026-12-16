package com.university.email.messaging;

import com.rabbitmq.client.Channel;
import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.service.EmailNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class EmailRegistrationListener {

    private static final Logger log = LoggerFactory.getLogger(EmailRegistrationListener.class);

    private final EmailNotificationService emailNotificationService;
    private final int maxAttempts;
    private final long backoffMs;

    public EmailRegistrationListener(
            EmailNotificationService emailNotificationService,
            @Value("${app.rabbitmq.retry.max-attempts:3}") int maxAttempts,
            @Value("${app.rabbitmq.retry.backoff-ms:500}") long backoffMs) {
        this.emailNotificationService = emailNotificationService;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.backoffMs = Math.max(0, backoffMs);
    }

    @RabbitListener(queues = "${app.rabbitmq.queue}", containerFactory = "manualAckContainerFactory")
    public void onRegistrationEvent(CourseRegistrationEvent event,
                                    Channel channel,
                                    @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        String notificationId = event != null ? event.notificationId() : "unknown";

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                emailNotificationService.handleRegistrationEvent(event);
                channel.basicAck(deliveryTag, false);
                return;
            } catch (IllegalArgumentException ex) {
                log.error("[EMAIL] Non-retryable invalid event (notificationId={}): {}. Routing to DLQ.",
                        notificationId, ex.getMessage());
                channel.basicNack(deliveryTag, false, false);
                return;
            } catch (RuntimeException ex) {
                if (attempt < maxAttempts) {
                    log.warn("[EMAIL] Attempt {}/{} failed for notificationId={}: {}. Retrying...",
                            attempt, maxAttempts, notificationId, ex.getMessage());
                    sleepBackoff(attempt);
                } else {
                    log.error("[EMAIL] All {} attempts failed for notificationId={}. Sending NACK (requeue=false) to DLQ.",
                            maxAttempts, notificationId, ex);
                    channel.basicNack(deliveryTag, false, false);
                }
            }
        }
    }

    private void sleepBackoff(int attempt) {
        if (backoffMs <= 0) {
            return;
        }
        try {
            Thread.sleep(backoffMs * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
