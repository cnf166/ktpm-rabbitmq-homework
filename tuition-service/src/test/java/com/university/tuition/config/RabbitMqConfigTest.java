package com.university.tuition.config;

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
        ReflectionTestUtils.setField(config, "tuitionQueueName", "tuition.registration.queue");
        ReflectionTestUtils.setField(config, "deadLetterExchangeName", "registration.dlx");
        ReflectionTestUtils.setField(config, "tuitionDeadLetterQueueName", "tuition.registration.dlq");

        FanoutExchange exchange = config.registrationEventsExchange();
        DirectExchange dlx = config.deadLetterExchange();
        Queue mainQueue = config.tuitionRegistrationQueue();
        Queue dlq = config.tuitionDeadLetterQueue();

        assertThat(exchange.isDurable()).isTrue();
        assertThat(dlx.isDurable()).isTrue();
        assertThat(mainQueue.isDurable()).isTrue();
        assertThat(mainQueue.getName()).isEqualTo("tuition.registration.queue");
        assertThat(mainQueue.getArguments())
                .containsEntry("x-dead-letter-exchange", "registration.dlx")
                .containsEntry("x-dead-letter-routing-key", "tuition.registration.dlq");
        assertThat(dlq.isDurable()).isTrue();
        assertThat(dlq.getName()).isEqualTo("tuition.registration.dlq");
    }
}
