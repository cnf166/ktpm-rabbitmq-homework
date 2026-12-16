package com.university.timetable.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitMqConfigTest {

    @Test
    void declaresDurableQueuesAndDeadLetterTopology() {
        RabbitMqConfig config = new RabbitMqConfig();
        ReflectionTestUtils.setField(config, "registrationExchangeName", "registration.events.exchange");
        ReflectionTestUtils.setField(config, "timetableQueueName", "timetable.registration.queue");
        ReflectionTestUtils.setField(config, "deadLetterExchangeName", "registration.dlx");
        ReflectionTestUtils.setField(config, "timetableDeadLetterQueueName", "timetable.registration.dlq");

        FanoutExchange exchange = config.registrationEventsExchange();
        DirectExchange dlx = config.deadLetterExchange();
        Queue mainQueue = config.timetableRegistrationQueue();
        Queue dlq = config.timetableDeadLetterQueue();

        assertThat(exchange.isDurable()).isTrue();
        assertThat(dlx.isDurable()).isTrue();
        assertThat(mainQueue.isDurable()).isTrue();
        assertThat(mainQueue.getName()).isEqualTo("timetable.registration.queue");
        assertThat(mainQueue.getArguments())
                .containsEntry("x-dead-letter-exchange", "registration.dlx")
                .containsEntry("x-dead-letter-routing-key", "timetable.registration.dlq");
        assertThat(dlq.isDurable()).isTrue();
        assertThat(dlq.getName()).isEqualTo("timetable.registration.dlq");
    }
}
