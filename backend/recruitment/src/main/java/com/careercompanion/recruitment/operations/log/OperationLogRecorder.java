package com.careercompanion.recruitment.operations.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.concurrent.RejectedExecutionException;

@Service
@Profile("identity")
public class OperationLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(OperationLogRecorder.class);

    private final OperationLogWriter writer;

    public OperationLogRecorder(OperationLogWriter writer) {
        this.writer = writer;
    }

    public void record(OperationLogEntry entry) {
        try {
            writer.write(entry);
        }
        catch (RejectedExecutionException exception) {
            log.warn(
                    "operationLog queueRejected traceId={} module={} action={} result={}",
                    entry.traceId(),
                    entry.module(),
                    entry.action(),
                    entry.result()
            );
        }
    }
}
