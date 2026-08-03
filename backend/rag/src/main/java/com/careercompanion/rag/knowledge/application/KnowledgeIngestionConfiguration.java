package com.careercompanion.rag.knowledge.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@Profile("identity")
public class KnowledgeIngestionConfiguration {

    @Bean(name = "knowledgeIngestionExecutor")
    Executor knowledgeIngestionExecutor(
            @Value("${career-companion.rag.ingestion.core-size:2}") int core,
            @Value("${career-companion.rag.ingestion.max-size:4}") int max,
            @Value("${career-companion.rag.ingestion.queue-capacity:20}")
            int queue
    ) {
        int coreSize = Math.max(1, core);
        int maxSize = Math.max(coreSize, max);
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(Math.max(1, queue));
        executor.setThreadNamePrefix("knowledge-ingestion-");
        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );
        executor.initialize();
        return executor;
    }
}
