package com.careercompanion.rag.knowledge.search;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@Profile("identity")
public class KnowledgeRetrievalConfiguration {

    @Bean(name = "knowledgeRetrievalExecutor")
    Executor knowledgeRetrievalExecutor(
            @Value("${career-companion.rag.retrieval.core-size:3}") int core,
            @Value("${career-companion.rag.retrieval.max-size:6}") int max,
            @Value("${career-companion.rag.retrieval.queue-capacity:30}") int queue
    ) {
        int coreSize = Math.max(3, core);
        int maxSize = Math.max(coreSize, max);
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(Math.max(0, queue));
        executor.setThreadNamePrefix("knowledge-retrieval-");
        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
