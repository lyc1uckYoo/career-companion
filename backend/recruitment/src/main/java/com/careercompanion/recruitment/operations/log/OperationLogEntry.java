package com.careercompanion.recruitment.operations.log;

import java.time.Instant;

public record OperationLogEntry(
        String actorType,
        Long actorId,
        String module,
        String action,
        String targetType,
        Long targetId,
        String result,
        String errorCode,
        long durationMs,
        String traceId,
        Instant occurredAt
) {

    public static OperationLogEntry success(
            String actorType,
            Long actorId,
            String module,
            String action,
            String targetType,
            Long targetId,
            long startedNanos,
            String traceId
    ) {
        return new OperationLogEntry(
                actorType,
                actorId,
                module,
                action,
                targetType,
                targetId,
                "SUCCESS",
                null,
                elapsedMillis(startedNanos),
                traceId,
                Instant.now()
        );
    }

    public static OperationLogEntry failure(
            String actorType,
            Long actorId,
            String module,
            String action,
            String targetType,
            Long targetId,
            String errorCode,
            long startedNanos,
            String traceId
    ) {
        return new OperationLogEntry(
                actorType,
                actorId,
                module,
                action,
                targetType,
                targetId,
                "FAILURE",
                errorCode,
                elapsedMillis(startedNanos),
                traceId,
                Instant.now()
        );
    }

    private static long elapsedMillis(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }
}
