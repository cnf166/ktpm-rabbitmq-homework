package com.university.timetable.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Value("${app.rabbitmq.exchange}")
    private String registrationExchangeName;

    @Value("${app.rabbitmq.queue}")
    private String timetableQueueName;

    @Value("${app.rabbitmq.dlx}")
    private String deadLetterExchangeName;

    @Value("${app.rabbitmq.dlq}")
    private String timetableDeadLetterQueueName;

    @Bean
    public FanoutExchange registrationEventsExchange() {
        return ExchangeBuilder.fanoutExchange(registrationExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(deadLetterExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public Queue timetableRegistrationQueue() {
        return QueueBuilder.durable(timetableQueueName)
                .deadLetterExchange(deadLetterExchangeName)
                .deadLetterRoutingKey(timetableDeadLetterQueueName)
                .build();
    }

    @Bean
    public Queue timetableDeadLetterQueue() {
        return QueueBuilder.durable(timetableDeadLetterQueueName).build();
    }

    @Bean
    public Binding timetableRegistrationBinding(Queue timetableRegistrationQueue,
                                                FanoutExchange registrationEventsExchange) {
        return BindingBuilder.bind(timetableRegistrationQueue).to(registrationEventsExchange);
    }

    @Bean
    public Binding timetableDeadLetterBinding(Queue timetableDeadLetterQueue,
                                              DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(timetableDeadLetterQueue)
                .to(deadLetterExchange)
                .with(timetableDeadLetterQueueName);
    }

    @Bean
    public MessageConverter jacksonJsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        return converter;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory manualAckContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);
        factory.setPrefetchCount(10);
        return factory;
    }
}
