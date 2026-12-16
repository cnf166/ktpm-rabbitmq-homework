package com.university.registration.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqConfig.class);

    @Value("${app.rabbitmq.exchange}")
    private String registrationExchangeName;

    @Bean
    public FanoutExchange registrationEventsExchange() {
        return ExchangeBuilder.fanoutExchange(registrationExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public MessageConverter jacksonJsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter messageConverter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter);
        rabbitTemplate.setMandatory(true);

        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            String correlationId = correlationData != null ? correlationData.getId() : "unknown";
            if (ack) {
                log.debug("Broker confirmed message with notificationId={}", correlationId);
            } else {
                log.error("Broker NACKed message with notificationId={}, cause={}", correlationId, cause);
            }
        });

        rabbitTemplate.setReturnsCallback(returned -> log.warn(
                "Unroutable message returned from exchange={} (replyCode={}, replyText={}). "
                        + "This usually means no consumer queues are bound yet.",
                returned.getExchange(),
                returned.getReplyCode(),
                returned.getReplyText()
        ));

        return rabbitTemplate;
    }
}
