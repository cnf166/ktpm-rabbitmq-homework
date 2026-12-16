package com.university.registration.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitMqConfigTest {

    @Test
    void declaresDurableFanoutExchangeAndJsonConverter() {
        RabbitMqConfig config = new RabbitMqConfig();
        ReflectionTestUtils.setField(config, "registrationExchangeName", "registration.events.exchange");

        FanoutExchange exchange = config.registrationEventsExchange();

        assertThat(exchange.getName()).isEqualTo("registration.events.exchange");
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
        assertThat(config.jacksonJsonMessageConverter()).isInstanceOf(JacksonJsonMessageConverter.class);
    }
}
