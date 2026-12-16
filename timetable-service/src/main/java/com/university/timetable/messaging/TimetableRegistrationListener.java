package com.university.timetable.messaging;

import com.rabbitmq.client.Channel;
import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.service.TimetableManagementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TimetableRegistrationListener {

    private static final Logger log = LoggerFactory.getLogger(TimetableRegistrationListener.class);

    private final TimetableManagementService timetableManagementService;
    private final int maxAttempts;
    private final long backoffMs;

    public TimetableRegistrationListener(
            TimetableManagementService timetableManagementService,
            @Value("${app.rabbitmq.retry.max-attempts:3}") int maxAttempts,
            @Value("${app.rabbitmq.retry.backoff-ms:500}") long backoffMs) {
        this.timetableManagementService = timetableManagementService;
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
                timetableManagementService.addCourse(event);
                channel.basicAck(deliveryTag, false);
                return;
            } catch (IllegalArgumentException ex) {
                log.error("[TIMETABLE] Non-retryable invalid event (notificationId={}): {}. Routing to DLQ.",
                        notificationId, ex.getMessage());
                channel.basicNack(deliveryTag, false, false);
                return;
            } catch (RuntimeException ex) {
                if (attempt < maxAttempts) {
                    log.warn("[TIMETABLE] Attempt {}/{} failed for notificationId={}: {}. Retrying...",
                            attempt, maxAttempts, notificationId, ex.getMessage());
                    sleepBackoff(attempt);
                } else {
                    log.error("[TIMETABLE] All {} attempts failed for notificationId={}. Sending NACK (requeue=false) to DLQ.",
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
