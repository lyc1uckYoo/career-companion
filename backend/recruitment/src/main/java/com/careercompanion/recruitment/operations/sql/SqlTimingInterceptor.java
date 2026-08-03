package com.careercompanion.recruitment.operations.sql;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Properties;
import java.util.concurrent.TimeUnit;

@Component
@Profile("identity")
@Intercepts({
        @Signature(
                type = Executor.class,
                method = "update",
                args = {MappedStatement.class, Object.class}
        ),
        @Signature(
                type = Executor.class,
                method = "query",
                args = {
                        MappedStatement.class,
                        Object.class,
                        RowBounds.class,
                        ResultHandler.class
                }
        )
})
public class SqlTimingInterceptor implements Interceptor {
    private static final Logger LOGGER =
            LoggerFactory.getLogger(SqlTimingInterceptor.class);

    private final long slowThresholdMs;

    public SqlTimingInterceptor(
            @Value("${career-companion.observability.sql-slow-threshold-ms:200}")
            long slowThresholdMs
    ) {
        this.slowThresholdMs = Math.max(0, slowThresholdMs);
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        MappedStatement statement =
                (MappedStatement) invocation.getArgs()[0];
        long startedAt = System.nanoTime();
        boolean success = false;
        try {
            Object result = invocation.proceed();
            success = true;
            return result;
        } finally {
            long durationMs = TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - startedAt);
            if (!success || durationMs >= slowThresholdMs) {
                LOGGER.warn(
                        "sqlTiming statementId={} command={} durationMs={} "
                                + "result={}",
                        statement.getId(),
                        statement.getSqlCommandType(),
                        durationMs,
                        success ? "SUCCESS" : "FAILED"
                );
            } else {
                LOGGER.debug(
                        "sqlTiming statementId={} command={} durationMs={} "
                                + "result=SUCCESS",
                        statement.getId(),
                        statement.getSqlCommandType(),
                        durationMs
                );
            }
        }
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
        // Spring configuration is the single source of truth.
    }
}
