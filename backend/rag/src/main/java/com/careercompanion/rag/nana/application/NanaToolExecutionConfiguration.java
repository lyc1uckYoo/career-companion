package com.careercompanion.rag.nana.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@Profile("identity")
public class NanaToolExecutionConfiguration {

    @Bean(name = "nanaToolExecutor")
    Executor nanaToolExecutor(
            @Value("${career-companion.nana.tools.core-size:4}") int core,
            @Value("${career-companion.nana.tools.max-size:8}") int max,
            @Value("${career-companion.nana.tools.queue-capacity:30}")
            int queue
    ) {
        int coreSize = Math.max(2, core);
        int maxSize = Math.max(coreSize, max);
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(Math.max(0, queue));
        executor.setThreadNamePrefix("nana-tool-");
        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        executor.initialize();
        return executor;
    }
}
