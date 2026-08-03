package com.careercompanion.recruitment.operations.log;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@EnableAsync
@Profile("identity")
public class OperationLogConfiguration {

    @Bean(name = "operationLogExecutor")
    Executor operationLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(256);
        executor.setThreadNamePrefix("cc-oplog-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setTaskDecorator(contextFreeDecorator());
        executor.initialize();
        return executor;
    }

    private TaskDecorator contextFreeDecorator() {
        return runnable -> () -> {
            try {
                runnable.run();
            }
            finally {
                // OperationLogEntry already carries an immutable actor/trace snapshot.
            }
        };
    }
}
