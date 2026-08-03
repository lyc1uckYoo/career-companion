package com.careercompanion.rag.nana.application;

import com.careercompanion.rag.nana.persistence.NanaWorkflowMapper;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NanaWorkflowServiceTest {

    @Test
    void persistsStepsAndKeepsFailedRevisionHistory() {
        NanaWorkflowMapper mapper = mock(NanaWorkflowMapper.class);
        when(mapper.insertWorkflow(
                any(), any(), any(), any(), any(), any()
        )).thenReturn(1);
        when(mapper.insertRevision(
                any(), any(Integer.class), any(), any(), any()
        )).thenReturn(1);
        when(mapper.insertStep(
                any(), any(), any(Integer.class), any(),
                any(Integer.class), any(), any(), any(), any(), any()
        )).thenReturn(1);
        NanaWorkflowService service = new NanaWorkflowService(
                mapper,
                new ObjectMapper()
        );
        NanaAgentPlan initial = plan(
                "查找全国 Java 岗位",
                "search",
                "job_search"
        );
        NanaWorkflowService.Run run = service.start(
                "conversation-1",
                "message-1",
                "trace-1",
                initial
        );

        NanaWorkflowService.StepSnapshot started =
                service.startToolStep(
                        run,
                        "job_search",
                        "node-1",
                        "查询真实岗位"
                );
        service.finishToolStep(
                run,
                started,
                NanaToolResult.error(
                        "job_search",
                        "查询暂时失败",
                        "node-1",
                        "NANA_TOOL_EXECUTION_FAILED"
                )
        );
        NanaWorkflowService.WorkflowSnapshot revised =
                service.revise(
                        run,
                        new NanaAgentPlan(
                                "恢复岗位推荐",
                                initial.constraints(),
                                List.of(new NanaAgentPlan.Step(
                                        "answer_failure",
                                        "说明失败并给出下一步",
                                        NanaAgentPlan.Action.RESPOND,
                                        null,
                                        "不伪造岗位结果"
                                ))
                        ),
                        "职位查询失败，改为受控降级"
                );

        assertThat(revised.revision()).isEqualTo(2);
        assertThat(revised.steps())
                .filteredOn(step -> step.revision() == 1)
                .extracting(NanaWorkflowService.StepSnapshot::status)
                .contains("FAILED", "SKIPPED");
        assertThat(revised.steps())
                .filteredOn(step -> step.revision() == 2)
                .extracting(NanaWorkflowService.StepSnapshot::status)
                .containsExactly("PENDING");
        verify(mapper).activateRevision(
                any(),
                eq("恢复岗位推荐"),
                eq(2),
                any()
        );
    }

    @Test
    void completesTrackedResponseAndWorkflow() {
        NanaWorkflowMapper mapper = mock(NanaWorkflowMapper.class);
        NanaWorkflowService service = new NanaWorkflowService(
                mapper,
                new ObjectMapper()
        );
        NanaWorkflowService.Run run = service.start(
                "conversation-1",
                "message-1",
                "trace-1",
                new NanaAgentPlan(
                        "回答用户",
                        List.of(),
                        List.of(new NanaAgentPlan.Step(
                                "answer",
                                "生成最终回答",
                                NanaAgentPlan.Action.RESPOND,
                                null,
                                "回答完成"
                        ))
                )
        );

        NanaWorkflowService.StepSnapshot started =
                service.startTerminalStep(
                        run,
                        NanaAgentPlan.Action.RESPOND,
                        "生成最终回答"
                );
        service.completeTerminalStep(run, started, "回答已完成");
        NanaWorkflowService.WorkflowSnapshot completed =
                service.finish(
                        run,
                        NanaWorkflowService.WorkflowStatus.COMPLETED,
                        null
                );

        assertThat(completed.status()).isEqualTo("COMPLETED");
        assertThat(completed.steps())
                .extracting(NanaWorkflowService.StepSnapshot::status)
                .containsExactly("SUCCEEDED");
        verify(mapper).finishWorkflow(
                any(),
                eq("COMPLETED"),
                eq(null),
                any()
        );
    }

    private NanaAgentPlan plan(
            String goal,
            String stepKey,
            String toolName
    ) {
        return new NanaAgentPlan(
                goal,
                List.of(new NanaAgentPlan.Constraint(
                        "城市",
                        "不限",
                        "用户明确声明"
                )),
                List.of(
                        new NanaAgentPlan.Step(
                                stepKey,
                                "查询真实岗位",
                                NanaAgentPlan.Action.TOOL,
                                toolName,
                                "返回可见岗位"
                        ),
                        new NanaAgentPlan.Step(
                                "answer",
                                "汇总结果",
                                NanaAgentPlan.Action.RESPOND,
                                null,
                                "回答用户"
                        )
                )
        );
    }
}
