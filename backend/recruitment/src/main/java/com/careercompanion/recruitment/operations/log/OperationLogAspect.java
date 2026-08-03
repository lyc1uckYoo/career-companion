package com.careercompanion.recruitment.operations.log;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.web.ApiException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Aspect
@Component
@Profile("identity")
public class OperationLogAspect {

    private final OperationLogRecorder recorder;

    public OperationLogAspect(OperationLogRecorder recorder) {
        this.recorder = recorder;
    }

    @Around("@annotation(operation)")
    public Object record(
            ProceedingJoinPoint joinPoint,
            OperationLogged operation
    ) throws Throwable {
        AuthenticatedPrincipal principal = PrincipalContext.get();
        String actorType = principal == null
                ? "SYSTEM"
                : principal.principalType().name();
        Long actorId = principal == null ? null : principal.principalId();
        Long targetId = targetId(joinPoint.getArgs(), operation);
        String targetType = operation.targetType().isBlank()
                ? null
                : operation.targetType();
        String traceId = UUID.randomUUID().toString();
        long startedAt = System.nanoTime();
        try {
            Object result = joinPoint.proceed();
            recorder.record(OperationLogEntry.success(
                    actorType,
                    actorId,
                    operation.module(),
                    operation.action(),
                    targetType,
                    targetId,
                    startedAt,
                    traceId
            ));
            return result;
        }
        catch (Throwable exception) {
            recorder.record(OperationLogEntry.failure(
                    actorType,
                    actorId,
                    operation.module(),
                    operation.action(),
                    targetType,
                    targetId,
                    errorCode(exception),
                    startedAt,
                    traceId
            ));
            throw exception;
        }
    }

    private Long targetId(Object[] arguments, OperationLogged operation) {
        int index = operation.targetIdArgument();
        if (index < 0 || index >= arguments.length) {
            return null;
        }
        Object value = arguments[index];
        return value instanceof Number number ? number.longValue() : null;
    }

    private String errorCode(Throwable exception) {
        return exception instanceof ApiException apiException
                ? apiException.code()
                : "INTERNAL_ERROR";
    }
}
