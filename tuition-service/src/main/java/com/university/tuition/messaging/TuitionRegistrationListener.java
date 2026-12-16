package com.university.tuition.messaging;

import com.rabbitmq.client.Channel;
import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.service.TuitionCalculationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TuitionRegistrationListener {

    private static final Logger log = LoggerFactory.getLogger(TuitionRegistrationListener.class);

    private final TuitionCalculationService tuitionCalculationService;
    private final int maxAttempts;
    private final long backoffMs;

    public TuitionRegistrationListener(
            TuitionCalculationService tuitionCalculationService,
            @Value("${app.rabbitmq.retry.max-attempts:3}") int maxAttempts,
            @Value("${app.rabbitmq.retry.backoff-ms:500}") long backoffMs) {
        this.tuitionCalculationService = tuitionCalculationService;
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
                tuitionCalculationService.calculateAndRecord(event);
                channel.basicAck(deliveryTag, false);
                return;
            } catch (IllegalArgumentException ex) {
                log.error("[TUITION] Non-retryable invalid event (notificationId={}): {}. Routing to DLQ.",
                        notificationId, ex.getMessage());
                channel.basicNack(deliveryTag, false, false);
                return;
            } catch (RuntimeException ex) {
                if (attempt < maxAttempts) {
                    log.warn("[TUITION] Attempt {}/{} failed for notificationId={}: {}. Retrying...",
                            attempt, maxAttempts, notificationId, ex.getMessage());
                    sleepBackoff(attempt);
                } else {
                    log.error("[TUITION] All {} attempts failed for notificationId={}. Sending NACK (requeue=false) to DLQ.",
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
