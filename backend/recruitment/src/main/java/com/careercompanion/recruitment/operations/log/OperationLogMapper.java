package com.careercompanion.recruitment.operations.log;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogMapper {

    @Insert("""
            INSERT INTO operation_log (
                actor_type, actor_id, module, action, target_type, target_id,
                result, error_code, duration_ms, trace_id, occurred_at
            ) VALUES (
                #{actorType}, #{actorId}, #{module}, #{action}, #{targetType}, #{targetId},
                #{result}, #{errorCode}, #{durationMs}, #{traceId}, #{occurredAt}
            )
            """)
    int insert(OperationLogEntry entry);
}
