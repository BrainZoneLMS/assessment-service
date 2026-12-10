package com.brainzone.assessment.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Khai báo hạ tầng RabbitMQ Topic Exchange dùng chung toàn hệ sinh thái LMS (ADR-001).
 */
@Configuration
public class RabbitMqConfig {

    public static final String LMS_EVENTS_EXCHANGE = "lms.events";

    @Bean
    public TopicExchange lmsEventsExchange() {
        return new TopicExchange(LMS_EVENTS_EXCHANGE, true, false);
    }
}
