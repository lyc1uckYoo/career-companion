package com.careercompanion.recruitment.operations.sql;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SqlTimingInterceptorTest {
    private final Executor executor = mock(Executor.class);
    private final MappedStatement statement = mock(MappedStatement.class);
    private final SqlTimingInterceptor interceptor = new SqlTimingInterceptor(0);

    @Test
    void recordsTimingWithoutChangingMapperResult() throws Throwable {
        when(statement.getId()).thenReturn("example.Mapper.update");
        when(statement.getSqlCommandType()).thenReturn(SqlCommandType.UPDATE);
        when(executor.update(statement, "value")).thenReturn(3);

        Object result = interceptedExecutor().update(statement, "value");

        assertThat(result).isEqualTo(3);
    }

    @Test
    void recordsFailureAndPreservesOriginalException() throws Exception {
        when(statement.getId()).thenReturn("example.Mapper.update");
        when(statement.getSqlCommandType()).thenReturn(SqlCommandType.UPDATE);
        when(executor.update(statement, "value"))
                .thenThrow(new IllegalStateException("database failed"));

        assertThatThrownBy(() -> interceptedExecutor().update(
                statement, "value"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database failed");
    }

    private Executor interceptedExecutor() {
        return (Executor) interceptor.plugin(executor);
    }
}
