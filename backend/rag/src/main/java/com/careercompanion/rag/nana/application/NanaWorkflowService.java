package com.careercompanion.rag.nana.application;

import com.careercompanion.rag.nana.persistence.NanaWorkflowMapper;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Profile("identity")
public class NanaWorkflowService {

    private final NanaWorkflowMapper mapper;
    private final ObjectMapper objectMapper;

    public NanaWorkflowService(
            NanaWorkflowMapper mapper,
            ObjectMapper objectMapper
    ) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Run start(
            String conversationId,
            String assistantMessageId,
            String traceId,
            NanaAgentPlan plan
    ) {
        Instant now = Instant.now();
        Run run = new Run(
                UUID.randomUUID().toString(),
                conversationId,
                assistantMessageId,
                traceId,
                plan
        );
        mapper.insertWorkflow(
                run.workflowId,
                conversationId,
                assistantMessageId,
                traceId,
                plan.goal(),
                now
        );
        insertRevision(run, "INITIAL_PLAN", now);
        return run;
    }

    @Transactional
    public StepSnapshot startToolStep(
            Run run,
            String toolName,
            String traceNodeId,
            String title
    ) {
        StepState step = run.steps.stream()
                .filter(item -> item.revision == run.revision)
                .filter(item -> item.status == StepStatus.PENDING)
                .filter(item -> item.action
                        == NanaAgentPlan.Action.TOOL)
                .filter(item -> toolName.equals(item.toolName))
                .findFirst()
                .orElseGet(() -> appendAdHocToolStep(
                        run,
                        toolName,
                        title
                ));
        step.status = StepStatus.RUNNING;
        step.attempt++;
        step.traceNodeId = traceNodeId;
        step.startedAt = Instant.now();
        mapper.startStep(
                step.stepId,
                traceNodeId,
                step.startedAt
        );
        return snapshot(step);
    }

    @Transactional
    public StepSnapshot finishToolStep(
            Run run,
            StepSnapshot started,
            NanaToolResult result
    ) {
        StepState step = requireStep(run, started.stepId());
        step.status = "SUCCESS".equals(result.status())
                ? StepStatus.SUCCEEDED
                : StepStatus.FAILED;
        step.resultSummary = limit(result.summary(), 500);
        step.errorCode = result.errorCode();
        step.completedAt = Instant.now();
        mapper.finishStep(
                step.stepId,
                step.status.name(),
                step.resultSummary,
                step.errorCode,
                step.completedAt
        );
        return snapshot(step);
    }

    @Transactional
    public StepSnapshot startTerminalStep(
            Run run,
            NanaAgentPlan.Action action,
            String title
    ) {
        StepState step = run.steps.stream()
                .filter(item -> item.revision == run.revision)
                .filter(item -> item.status == StepStatus.PENDING)
                .filter(item -> item.action == action)
                .findFirst()
                .orElseGet(() -> appendAdHocTerminalStep(
                        run,
                        action,
                        title
                ));
        step.status = StepStatus.RUNNING;
        step.attempt++;
        step.startedAt = Instant.now();
        mapper.startStep(step.stepId, null, step.startedAt);
        return snapshot(step);
    }

    @Transactional
    public StepSnapshot completeTerminalStep(
            Run run,
            StepSnapshot started,
            String summary
    ) {
        StepState step = requireStep(run, started.stepId());
        step.status = StepStatus.SUCCEEDED;
        step.resultSummary = limit(summary, 500);
        step.completedAt = Instant.now();
        mapper.finishStep(
                step.stepId,
                step.status.name(),
                step.resultSummary,
                null,
                step.completedAt
        );
        return snapshot(step);
    }

    @Transactional
    public WorkflowSnapshot revise(
            Run run,
            NanaAgentPlan revised,
            String reason
    ) {
        Instant now = Instant.now();
        mapper.skipPendingSteps(
                run.workflowId,
                run.revision,
                limit(reason, 500),
                now
        );
        run.steps.stream()
                .filter(step -> step.status == StepStatus.PENDING)
                .forEach(step -> {
                    step.status = StepStatus.SKIPPED;
                    step.resultSummary = limit(reason, 500);
                    step.completedAt = now;
                });
        run.revision++;
        run.plan = revised;
        run.steps.addAll(states(revised, run.revision));
        insertRevision(run, limit(reason, 500), now);
        mapper.activateRevision(
                run.workflowId,
                revised.goal(),
                run.revision,
                now
        );
        return snapshot(run);
    }

    @Transactional
    public WorkflowSnapshot finish(
            Run run,
            WorkflowStatus status,
            String failureCode
    ) {
        if (run.status != WorkflowStatus.RUNNING) {
            return snapshot(run);
        }
        Instant now = Instant.now();
        mapper.skipPendingSteps(
                run.workflowId,
                run.revision,
                "工作流已结束",
                now
        );
        run.steps.stream()
                .filter(step -> step.status == StepStatus.PENDING)
                .forEach(step -> {
                    step.status = StepStatus.SKIPPED;
                    step.resultSummary = "工作流已结束";
                    step.completedAt = now;
                });
        run.status = status;
        run.failureCode = failureCode;
        mapper.finishWorkflow(
                run.workflowId,
                status.name(),
                failureCode,
                now
        );
        return snapshot(run);
    }

    public WorkflowSnapshot snapshot(Run run) {
        return new WorkflowSnapshot(
                run.workflowId,
                run.status.name(),
                run.revision,
                run.plan.goal(),
                run.plan.constraints(),
                run.steps.stream().map(this::snapshot).toList(),
                run.failureCode
        );
    }

    public NanaAgentPlan plan(Run run) {
        return run.plan;
    }

    private void insertRevision(
            Run run,
            String reason,
            Instant now
    ) {
        mapper.insertRevision(
                run.workflowId,
                run.revision,
                reason,
                json(run.plan),
                now
        );
        for (StepState step : run.steps) {
            if (step.revision != run.revision) {
                continue;
            }
            mapper.insertStep(
                    step.stepId,
                    run.workflowId,
                    run.revision,
                    step.stepKey,
                    step.ordinal,
                    step.title,
                    step.action.name(),
                    step.toolName,
                    step.successCriteria,
                    now
            );
        }
    }

    private StepState appendAdHocToolStep(
            Run run,
            String toolName,
            String title
    ) {
        StepState step = new StepState(
                UUID.randomUUID().toString(),
                run.revision,
                "runtime_tool_" + (run.steps.size() + 1),
                run.steps.size() + 1,
                limit(title, 200),
                NanaAgentPlan.Action.TOOL,
                toolName,
                "工具成功返回受控结果"
        );
        run.steps.add(step);
        mapper.insertStep(
                step.stepId,
                run.workflowId,
                run.revision,
                step.stepKey,
                step.ordinal,
                step.title,
                step.action.name(),
                step.toolName,
                step.successCriteria,
                Instant.now()
        );
        return step;
    }

    private StepState appendAdHocTerminalStep(
            Run run,
            NanaAgentPlan.Action action,
            String title
    ) {
        StepState step = new StepState(
                UUID.randomUUID().toString(),
                run.revision,
                "runtime_" + action.name().toLowerCase()
                        + "_" + (run.steps.size() + 1),
                run.steps.size() + 1,
                limit(title, 200),
                action,
                null,
                "向用户返回与目标一致的结果"
        );
        run.steps.add(step);
        mapper.insertStep(
                step.stepId,
                run.workflowId,
                run.revision,
                step.stepKey,
                step.ordinal,
                step.title,
                step.action.name(),
                null,
                step.successCriteria,
                Instant.now()
        );
        return step;
    }

    private List<StepState> states(
            NanaAgentPlan plan,
            int revision
    ) {
        List<StepState> result = new ArrayList<>();
        int ordinal = 0;
        for (NanaAgentPlan.Step step : plan.steps()) {
            result.add(new StepState(
                    UUID.randomUUID().toString(),
                    revision,
                    step.stepKey(),
                    ++ordinal,
                    step.title(),
                    step.action(),
                    step.toolName(),
                    step.successCriteria()
            ));
        }
        return result;
    }

    private StepState requireStep(Run run, String stepId) {
        return run.steps.stream()
                .filter(step -> step.stepId.equals(stepId))
                .findFirst()
                .orElseThrow();
    }

    private StepSnapshot snapshot(StepState step) {
        return new StepSnapshot(
                step.stepId,
                step.revision,
                step.stepKey,
                step.ordinal,
                step.title,
                step.action.name(),
                step.toolName,
                step.successCriteria,
                step.status.name(),
                step.attempt,
                step.traceNodeId,
                step.resultSummary,
                step.errorCode
        );
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Unable to persist Agent plan",
                    exception
            );
        }
    }

    private String limit(String value, int max) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.length() <= max
                ? normalized
                : normalized.substring(0, max);
    }

    public enum WorkflowStatus {
        RUNNING,
        COMPLETED,
        FAILED,
        CANCELLED,
        STEP_LIMIT
    }

    private enum StepStatus {
        PENDING,
        RUNNING,
        SUCCEEDED,
        FAILED,
        SKIPPED
    }

    public static final class Run {
        private final String workflowId;
        private final String conversationId;
        private final String assistantMessageId;
        private final String traceId;
        private NanaAgentPlan plan;
        private int revision = 1;
        private List<StepState> steps;
        private WorkflowStatus status = WorkflowStatus.RUNNING;
        private String failureCode;

        private Run(
                String workflowId,
                String conversationId,
                String assistantMessageId,
                String traceId,
                NanaAgentPlan plan
        ) {
            this.workflowId = workflowId;
            this.conversationId = conversationId;
            this.assistantMessageId = assistantMessageId;
            this.traceId = traceId;
            this.plan = plan;
            this.steps = new ArrayList<>();
            int ordinal = 0;
            for (NanaAgentPlan.Step step : plan.steps()) {
                this.steps.add(new StepState(
                        UUID.randomUUID().toString(),
                        1,
                        step.stepKey(),
                        ++ordinal,
                        step.title(),
                        step.action(),
                        step.toolName(),
                        step.successCriteria()
                ));
            }
        }
    }

    private static final class StepState {
        private final String stepId;
        private final int revision;
        private final String stepKey;
        private final int ordinal;
        private final String title;
        private final NanaAgentPlan.Action action;
        private final String toolName;
        private final String successCriteria;
        private StepStatus status = StepStatus.PENDING;
        private int attempt;
        private String traceNodeId;
        private String resultSummary;
        private String errorCode;
        private Instant startedAt;
        private Instant completedAt;

        private StepState(
                String stepId,
                int revision,
                String stepKey,
                int ordinal,
                String title,
                NanaAgentPlan.Action action,
                String toolName,
                String successCriteria
        ) {
            this.stepId = stepId;
            this.revision = revision;
            this.stepKey = stepKey;
            this.ordinal = ordinal;
            this.title = title;
            this.action = action;
            this.toolName = toolName;
            this.successCriteria = successCriteria;
        }
    }

    public record StepSnapshot(
            String stepId,
            int revision,
            String stepKey,
            int ordinal,
            String title,
            String action,
            String toolName,
            String successCriteria,
            String status,
            int attempt,
            String traceNodeId,
            String resultSummary,
            String errorCode
    ) {
    }

    public record WorkflowSnapshot(
            String workflowId,
            String status,
            int revision,
            String goal,
            List<NanaAgentPlan.Constraint> constraints,
            List<StepSnapshot> steps,
            String failureCode
    ) {
        public WorkflowSnapshot {
            constraints = constraints == null
                    ? List.of()
                    : List.copyOf(constraints);
            steps = steps == null ? List.of() : List.copyOf(steps);
        }
    }
}
