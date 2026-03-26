package com.example.demo.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String LOC_JOB_QUEUE = "loc.job.queue";

    @Bean
    public Queue locJobQueue() {
        return new Queue(LOC_JOB_QUEUE, true);
    }
}