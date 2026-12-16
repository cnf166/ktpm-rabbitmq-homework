package com.university.registration.messaging;

import com.university.registration.dto.CourseRegistrationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RegistrationEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private RegistrationEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new RegistrationEventPublisher(rabbitTemplate, "registration.events.exchange", 5);
    }

    @Test
    void publish_sendsPersistentMessageToFanoutExchange() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-123", "SV001", "INT3306", 3);

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq("registration.events.exchange"),
                eq(""),
                eq(event),
                any(MessagePostProcessor.class),
                any(CorrelationData.class)
        );

        publisher.publish(event);

        ArgumentCaptor<MessagePostProcessor> processorCaptor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbitTemplate).convertAndSend(
                eq("registration.events.exchange"),
                eq(""),
                eq(event),
                processorCaptor.capture(),
                any(CorrelationData.class)
        );

        Message processed = processorCaptor.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
        assertThat(processed.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(processed.getMessageProperties().getMessageId()).isEqualTo("notif-123");
    }

    @Test
    void publish_throwsWhenBrokerNacksMessage() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-999", "SV001", "INT3306", 3);

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            correlationData.getFuture().complete(new CorrelationData.Confirm(false, "exchange missing"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq("registration.events.exchange"),
                eq(""),
                eq(event),
                any(MessagePostProcessor.class),
                any(CorrelationData.class)
        );

        assertThatThrownBy(() -> publisher.publish(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("notif-999")
                .hasMessageContaining("exchange missing");
    }
}
