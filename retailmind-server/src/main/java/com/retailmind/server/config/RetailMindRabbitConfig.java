package com.retailmind.server.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableRabbit
@EnableScheduling
public class RetailMindRabbitConfig {

    public static final String BUSINESS_EXCHANGE = "retailmind.business.exchange";
    public static final String NOTIFICATION_QUEUE = "retailmind.notification.queue";
    public static final String DEAD_LETTER_EXCHANGE = "retailmind.business.dlx";
    public static final String NOTIFICATION_DLQ = "retailmind.notification.dlq";
    public static final String NOTIFICATION_FAILED_ROUTING_KEY = "notification.failed";

    @Bean
    public TopicExchange retailMindBusinessExchange() {
        return new TopicExchange(BUSINESS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange retailMindDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue retailMindNotificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(NOTIFICATION_FAILED_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue retailMindNotificationDeadLetterQueue() {
        return QueueBuilder.durable(NOTIFICATION_DLQ).build();
    }

    @Bean
    public Binding retailMindNotificationBinding(
            @Qualifier("retailMindNotificationQueue") Queue retailMindNotificationQueue,
            TopicExchange retailMindBusinessExchange
    ) {
        return BindingBuilder.bind(retailMindNotificationQueue)
                .to(retailMindBusinessExchange)
                .with("#");
    }

    @Bean
    public Binding retailMindNotificationDeadLetterBinding(
            @Qualifier("retailMindNotificationDeadLetterQueue") Queue retailMindNotificationDeadLetterQueue,
            DirectExchange retailMindDeadLetterExchange
    ) {
        return BindingBuilder.bind(retailMindNotificationDeadLetterQueue)
                .to(retailMindDeadLetterExchange)
                .with(NOTIFICATION_FAILED_ROUTING_KEY);
    }

    @Bean
    public MessageConverter retailMindRabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
