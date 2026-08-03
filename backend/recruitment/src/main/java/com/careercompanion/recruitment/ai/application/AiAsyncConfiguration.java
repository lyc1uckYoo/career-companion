package com.careercompanion.recruitment.ai.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@Profile("identity")
public class AiAsyncConfiguration {

    @Bean(name = "careerAiExecutor")
    Executor careerAiExecutor(
            @Value("${career-companion.ai.concurrency.core-size:2}")
            int corePoolSize,
            @Value("${career-companion.ai.concurrency.max-size:4}")
            int maxPoolSize,
            @Value("${career-companion.ai.concurrency.queue-capacity:20}")
            int queueCapacity
    ) {
        int coreSize = Math.max(1, corePoolSize);
        int maxSize = Math.max(coreSize, maxPoolSize);
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(Math.max(0, queueCapacity));
        executor.setThreadNamePrefix("career-ai-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
