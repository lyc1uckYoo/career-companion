package com.careercompanion.recruitment.operations.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Profile("identity")
public class OperationLogWriter {

    private static final Logger log = LoggerFactory.getLogger(OperationLogWriter.class);

    private final OperationLogMapper mapper;

    public OperationLogWriter(OperationLogMapper mapper) {
        this.mapper = mapper;
    }

    @Async("operationLogExecutor")
    public void write(OperationLogEntry entry) {
        try {
            mapper.insert(entry);
        }
        catch (RuntimeException exception) {
            log.warn(
                    "operationLog persistenceFailed traceId={} module={} action={} result={}",
                    entry.traceId(),
                    entry.module(),
                    entry.action(),
                    entry.result()
            );
        }
    }
}
