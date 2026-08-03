package com.careercompanion.rag.nana.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

@Mapper
public interface NanaWorkflowMapper {

    @Insert("""
            INSERT INTO nana_agent_workflow (
                workflow_id, conversation_id, assistant_message_id,
                trace_id, goal, status, current_revision,
                created_at, updated_at
            ) VALUES (
                #{workflowId}, #{conversationId}, #{assistantMessageId},
                #{traceId}, #{goal}, 'RUNNING', 1,
                #{createdAt}, #{createdAt}
            )
            """)
    int insertWorkflow(
            @Param("workflowId") String workflowId,
            @Param("conversationId") String conversationId,
            @Param("assistantMessageId") String assistantMessageId,
            @Param("traceId") String traceId,
            @Param("goal") String goal,
            @Param("createdAt") Instant createdAt
    );

    @Insert("""
            INSERT INTO nana_agent_plan_revision (
                workflow_id, revision_no, reason, plan_json, created_at
            ) VALUES (
                #{workflowId}, #{revisionNo}, #{reason},
                CAST(#{planJson} AS JSON), #{createdAt}
            )
            """)
    int insertRevision(
            @Param("workflowId") String workflowId,
            @Param("revisionNo") int revisionNo,
            @Param("reason") String reason,
            @Param("planJson") String planJson,
            @Param("createdAt") Instant createdAt
    );

    @Insert("""
            INSERT INTO nana_agent_plan_step (
                step_id, workflow_id, revision_no, step_key,
                ordinal_no, title, action_type, tool_name,
                success_criteria, status, created_at, updated_at
            ) VALUES (
                #{stepId}, #{workflowId}, #{revisionNo}, #{stepKey},
                #{ordinalNo}, #{title}, #{actionType}, #{toolName},
                #{successCriteria}, 'PENDING', #{createdAt}, #{createdAt}
            )
            """)
    int insertStep(
            @Param("stepId") String stepId,
            @Param("workflowId") String workflowId,
            @Param("revisionNo") int revisionNo,
            @Param("stepKey") String stepKey,
            @Param("ordinalNo") int ordinalNo,
            @Param("title") String title,
            @Param("actionType") String actionType,
            @Param("toolName") String toolName,
            @Param("successCriteria") String successCriteria,
            @Param("createdAt") Instant createdAt
    );

    @Update("""
            UPDATE nana_agent_plan_step
            SET status = 'RUNNING',
                attempt_no = attempt_no + 1,
                trace_node_id = #{traceNodeId},
                started_at = COALESCE(started_at, #{startedAt}),
                updated_at = #{startedAt}
            WHERE step_id = #{stepId}
              AND status = 'PENDING'
            """)
    int startStep(
            @Param("stepId") String stepId,
            @Param("traceNodeId") String traceNodeId,
            @Param("startedAt") Instant startedAt
    );

    @Update("""
            UPDATE nana_agent_plan_step
            SET status = #{status},
                result_summary = #{resultSummary},
                error_code = #{errorCode},
                completed_at = #{completedAt},
                updated_at = #{completedAt}
            WHERE step_id = #{stepId}
              AND status IN ('PENDING', 'RUNNING')
            """)
    int finishStep(
            @Param("stepId") String stepId,
            @Param("status") String status,
            @Param("resultSummary") String resultSummary,
            @Param("errorCode") String errorCode,
            @Param("completedAt") Instant completedAt
    );

    @Update("""
            UPDATE nana_agent_plan_step
            SET status = 'SKIPPED',
                result_summary = #{reason},
                completed_at = #{completedAt},
                updated_at = #{completedAt}
            WHERE workflow_id = #{workflowId}
              AND revision_no = #{revisionNo}
              AND status = 'PENDING'
            """)
    int skipPendingSteps(
            @Param("workflowId") String workflowId,
            @Param("revisionNo") int revisionNo,
            @Param("reason") String reason,
            @Param("completedAt") Instant completedAt
    );

    @Update("""
            UPDATE nana_agent_workflow
            SET goal = #{goal},
                current_revision = #{revisionNo},
                updated_at = #{updatedAt}
            WHERE workflow_id = #{workflowId}
              AND status = 'RUNNING'
            """)
    int activateRevision(
            @Param("workflowId") String workflowId,
            @Param("goal") String goal,
            @Param("revisionNo") int revisionNo,
            @Param("updatedAt") Instant updatedAt
    );

    @Update("""
            UPDATE nana_agent_workflow
            SET status = #{status},
                failure_code = #{failureCode},
                completed_at = #{completedAt},
                updated_at = #{completedAt}
            WHERE workflow_id = #{workflowId}
              AND status = 'RUNNING'
            """)
    int finishWorkflow(
            @Param("workflowId") String workflowId,
            @Param("status") String status,
            @Param("failureCode") String failureCode,
            @Param("completedAt") Instant completedAt
    );
}
