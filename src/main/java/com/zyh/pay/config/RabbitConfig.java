package com.zyh.pay.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String PAY_EXCHANGE = "pay.exchange";
    public static final String BIZ_NOTIFY_QUEUE = "pay.biz.notify.queue";
    public static final String PAY_SUCCESS_ROUTING_KEY = "pay.success";

    @Bean
    public TopicExchange payExchange() {
        return new TopicExchange(PAY_EXCHANGE, true, false);
    }

    @Bean
    public Queue bizNotifyQueue() {
        return new Queue(BIZ_NOTIFY_QUEUE, true);
    }

    @Bean
    public Binding bizNotifyBinding() {
        return BindingBuilder.bind(bizNotifyQueue()).to(payExchange()).with(PAY_SUCCESS_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        return template;
    }
}
