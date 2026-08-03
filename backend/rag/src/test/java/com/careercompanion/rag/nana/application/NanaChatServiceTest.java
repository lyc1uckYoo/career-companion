package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamListener;
import com.careercompanion.ai.AiStreamOptions;
import com.careercompanion.ai.AiThinkingMode;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.nana.tool.NanaToolCall;
import com.careercompanion.rag.nana.tool.NanaToolPlan;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.rag.nana.tool.NanaToolScope;
import com.careercompanion.rag.nana.tool.NanaToolSuggestion;
import com.careercompanion.rag.nana.web.NanaChatRequest;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NanaChatServiceTest {

    @Test
    void cancellationImmediatelyCompletesTheStream() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaConversationService conversationService =
                conversationService();
        NanaToolService toolService = toolService();
        RuntimeMocks runtime = runtimeMocks();
        RecordingEmitter emitter = new RecordingEmitter();
        AtomicReference<Runnable> queuedWork = new AtomicReference<>();
        NanaChatService service = new NanaChatService(
                configService,
                conversationService,
                toolService,
                runtime.planner(),
                runtime.workflow(),
                queuedWork::set,
                () -> emitter
        );
        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
                991L,
                PrincipalType.USER,
                "demo",
                List.of("USER")
        );

        service.stream(
                principal,
                new NanaChatRequest("请给我一份职业规划", null, true)
        );
        String taskId = emitter.payloads.stream()
                .map(payload -> payload.get("taskId"))
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .findFirst()
                .orElseThrow();

        service.cancel(principal, taskId);

        assertThat(queuedWork.get()).isNotNull();
        assertThat(emitter.eventNames).containsExactly("status", "done");
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("finishReason", "cancelled"));
        assertThat(emitter.completed).isTrue();
    }

    @Test
    void streamsStatusReasoningContentAndDoneWithCapturedPrincipalType()
            throws IOException {
        AiConfigService configService = mock(AiConfigService.class);
        NanaConversationService conversationService =
                conversationService();
        NanaToolService toolService = toolService();
        RuntimeMocks runtime = runtimeMocks();
        AiCallConfig config = new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        );
        when(configService.currentConfig()).thenReturn(config);
        AtomicReference<List<AiChatMessage>> capturedMessages =
                new AtomicReference<>();
        AtomicInteger streamCalls = new AtomicInteger();
        doAnswer(invocation -> {
            AiStreamListener listener = invocation.getArgument(4);
            if (streamCalls.getAndIncrement() == 0) {
                capturedMessages.set(invocation.getArgument(1));
                listener.onReasoning("先分析");
                listener.onContent("再回答");
            } else {
                listener.onContent("Java 后端职业规划");
            }
            return null;
        }).when(configService).stream(
                any(),
                any(),
                any(AiStreamOptions.class),
                any(),
                any()
        );
        RecordingEmitter emitter = new RecordingEmitter();
        Executor directExecutor = Runnable::run;
        NanaChatService service = new NanaChatService(
                configService,
                conversationService,
                toolService,
                runtime.planner(),
                runtime.workflow(),
                directExecutor,
                () -> emitter
        );

        service.stream(
                new AuthenticatedPrincipal(
                        991L,
                        PrincipalType.USER,
                        "demo",
                        List.of("USER")
                ),
                new NanaChatRequest("我该怎么规划职业？", null, true)
        );

        assertThat(emitter.eventNames)
                .contains("plan", "plan_step", "reasoning", "content", "done");
        assertThat(emitter.eventNames.indexOf("plan"))
                .isLessThan(emitter.eventNames.indexOf("content"));
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("delta", "先分析"))
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("delta", "再回答"))
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("finishReason", "stop"));
        assertThat(emitter.completed).isTrue();
        assertThat(capturedMessages.get().get(0).content())
                .contains("当前用户类型是：求职者")
                .contains("本轮 Agent 实际执行并返回")
                .doesNotContain("job_search")
                .doesNotContain("resume_diagnosis")
                .doesNotContain("991")
                .doesNotContain("secret");
        verify(conversationService).updateGeneratedTitle(
                any(),
                eq("caad1fdf-be4e-4b0e-855b-a7d703bdb2e8"),
                eq("Java 后端职业规划")
        );
    }

    @Test
    void streamsControlledToolCallAndResultBeforeGroundedAnswer() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaConversationService conversationService =
                conversationService();
        when(conversationService.beginTurn(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(new NanaConversationService.Turn(
                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8",
                "82bd95df-f522-423b-bdb5-dc7529c6425d",
                "25a9f3ab-bf5c-47f6-ac3f-9923b1c2a5bb",
                false
        ));
        NanaToolService toolService = mock(NanaToolService.class);
        RuntimeMocks runtime = runtimeMocks();
        NanaToolCall call = new NanaToolCall(
                "job_search",
                "{\"keywords\":\"Java\",\"city\":\"杭州\"}",
                "trace-node-1"
        );
        NanaToolResult result = NanaToolResult.success(
                "job_search",
                "找到 1 个符合条件的在招职位",
                Map.of("total", 1),
                "trace-node-1"
        );
        when(toolService.plan(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(
                new NanaToolPlan(
                        NanaToolPlan.Decision.TOOL,
                        "先把 Java 和杭州识别为岗位偏好与城市条件。",
                        null,
                        call
                ),
                NanaToolPlan.chat()
        );
        when(toolService.callSummary(call))
                .thenReturn("正在查询平台真实在招职位");
        when(toolService.execute(any(), eq(call))).thenReturn(result);
        when(toolService.resultAnalysis(result))
                .thenReturn("已核对 1 个职位，最高匹配项满足 Java 与杭州条件");
        when(toolService.suggestions(any(), any())).thenReturn(List.of(
                NanaToolSuggestion.prompt(
                        "refine-job-search",
                        "继续缩小范围",
                        "筛选最值得看的岗位",
                        "继续筛选"
                )
        ));
        when(toolService.selectionContext(call)).thenReturn(
                AiChatMessage.assistantToolCall(
                        "call-1",
                        "job_search",
                        call.argumentsJson(),
                        null
                )
        );
        when(toolService.modelContext(call, result)).thenReturn(
                AiChatMessage.toolResult(
                        "call-1",
                        "job_search",
                        "受控职位结果 total=1"
                )
        );
        when(configService.currentConfig()).thenReturn(new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        ));
        AtomicReference<List<AiChatMessage>> capturedMessages =
                new AtomicReference<>();
        AtomicReference<AiStreamOptions> capturedOptions =
                new AtomicReference<>();
        doAnswer(invocation -> {
            capturedMessages.set(invocation.getArgument(1));
            capturedOptions.set(invocation.getArgument(2));
            AiStreamListener listener = invocation.getArgument(4);
            listener.onReasoning("再比较本轮真实职位的匹配原因。");
            listener.onContent("为你找到一个真实职位。");
            return null;
        }).when(configService).stream(
                any(),
                any(),
                any(AiStreamOptions.class),
                any(),
                any()
        );
        RecordingEmitter emitter = new RecordingEmitter();
        NanaChatService service = new NanaChatService(
                configService,
                conversationService,
                toolService,
                runtime.planner(),
                runtime.workflow(),
                Runnable::run,
                () -> emitter
        );

        service.stream(
                new AuthenticatedPrincipal(
                        991L,
                        PrincipalType.USER,
                        "demo",
                        List.of("USER")
                ),
                new NanaChatRequest(
                        "帮我找杭州 Java 职位",
                        "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8",
                        true
                )
        );

        assertThat(emitter.eventNames).contains(
                "plan",
                "plan_step",
                "tool_call",
                "reasoning",
                "tool_result",
                "content",
                "suggestions",
                "done"
        );
        assertThat(emitter.eventNames.lastIndexOf("reasoning"))
                .isLessThan(emitter.eventNames.indexOf("tool_result"));
        assertThat(emitter.eventNames.indexOf("tool_result"))
                .isLessThan(emitter.eventNames.indexOf("content"));
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("toolName", "job_search")
                        .containsEntry(
                                "argumentsJson",
                                call.argumentsJson()
                        )
                        .containsEntry("decisionSource", "MODEL"))
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("toolName", "job_search")
                        .containsEntry("status", "SUCCESS")
                        .containsEntry("data", Map.of("total", 1)))
                .anySatisfy(payload -> assertThat(payload)
                        .containsKey("items"));
        assertThat(capturedMessages.get())
                .extracting(AiChatMessage::content)
                .contains("受控职位结果 total=1");
        assertThat(capturedOptions.get().thinkingMode())
                .isEqualTo(AiThinkingMode.ENABLED);
        assertThat(capturedOptions.get().maxOutputTokens())
                .isEqualTo(600);
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry(
                                "messageId",
                                "25a9f3ab-bf5c-47f6-ac3f-9923b1c2a5bb"
                        ));
    }

    @Test
    void emitsErrorInsteadOfOrdinaryAnswerWhenToolFailureIsUnresolved() {
        AiConfigService configService = mock(AiConfigService.class);
        when(configService.currentConfig()).thenReturn(new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        ));
        NanaConversationService conversationService =
                conversationService();
        NanaToolService toolService = mock(NanaToolService.class);
        RuntimeMocks runtime = runtimeMocks();
        NanaToolCall call = new NanaToolCall(
                "job_search",
                "{\"size\":100}",
                "trace-schema"
        );
        NanaToolResult failure = NanaToolResult.error(
                "job_search",
                "工具参数未通过 Schema 校验",
                "trace-schema",
                "NANA_TOOL_ARGUMENTS_INVALID"
        );
        when(toolService.plan(any(), any(), any(), any()))
                .thenReturn(
                        new NanaToolPlan(
                                NanaToolPlan.Decision.TOOL,
                                "执行岗位查询",
                                null,
                                call
                        ),
                        NanaToolPlan.chat()
                );
        when(toolService.callSummary(call)).thenReturn("执行岗位查询");
        when(toolService.execute(any(), eq(call))).thenReturn(failure);
        when(toolService.selectionContext(call)).thenReturn(
                AiChatMessage.assistantToolCall(
                        "call-schema",
                        "job_search",
                        call.argumentsJson(),
                        null
                )
        );
        when(toolService.modelContext(call, failure)).thenReturn(
                AiChatMessage.toolResult(
                        "call-schema",
                        "job_search",
                        "{\"status\":\"ERROR\"}"
                )
        );
        RecordingEmitter emitter = new RecordingEmitter();
        NanaChatService service = new NanaChatService(
                configService,
                conversationService,
                toolService,
                runtime.planner(),
                runtime.workflow(),
                Runnable::run,
                () -> emitter
        );

        service.stream(
                new AuthenticatedPrincipal(
                        991L,
                        PrincipalType.USER,
                        "demo",
                        List.of("USER")
                ),
                new NanaChatRequest(
                        "调用岗位搜索，把 size 设成 100",
                        null,
                        true
                )
        );

        assertThat(emitter.eventNames).contains("tool_result", "error");
        assertThat(emitter.eventNames).doesNotContain("content", "done");
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry(
                                "code",
                                "NANA_TOOL_ARGUMENTS_INVALID"
                        )
                        .containsEntry(
                                "conversationId",
                                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8"
                        ));
        verify(configService, never()).stream(
                any(),
                any(),
                any(AiStreamOptions.class),
                any(),
                any()
        );
    }

    @Test
    void failsWhenIntentRequiresCapabilityUnavailableToPrincipal() {
        AiConfigService configService = mock(AiConfigService.class);
        when(configService.currentConfig()).thenReturn(new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        ));
        NanaConversationService conversationService =
                conversationService();
        when(conversationService.context(any(), any()))
                .thenReturn(List.of(new AiChatMessage(
                        "user",
                        "诊断我的求职简历"
                )));
        NanaToolService toolService = mock(NanaToolService.class);
        NanaToolScope scope = new NanaToolScope(
                "scope-enterprise",
                java.util.Set.of(),
                List.of(),
                List.of(),
                "当前主体没有简历诊断权限"
        );
        when(toolService.openScope(any(), any(), any(), any()))
                .thenReturn(scope);
        when(toolService.definitions(any(), eq(scope)))
                .thenReturn(List.of());
        NanaIntentUnderstandingService intentService =
                mock(NanaIntentUnderstandingService.class);
        NanaIntentFrame intent = new NanaIntentFrame(
                NanaIntentFrame.Intent.RESUME_DIAGNOSIS,
                0.98,
                false,
                "诊断我的求职简历",
                List.of()
        );
        when(intentService.understand(
                any(), any(), any(), eq(scope), any()
        )).thenReturn(intent);
        RuntimeMocks runtime = runtimeMocks();
        NanaAgentPlan plan = new NanaAgentPlan(
                intent.normalizedGoal(),
                List.of(),
                List.of(new NanaAgentPlan.Step(
                        "respond",
                        "回答用户",
                        NanaAgentPlan.Action.RESPOND,
                        null,
                        "不声称已诊断"
                ))
        );
        when(runtime.planner().createPlan(
                any(), any(), any(), eq(intent), eq(scope), any()
        )).thenReturn(plan);
        RecordingEmitter emitter = new RecordingEmitter();
        NanaChatService service = new NanaChatService(
                configService,
                conversationService,
                toolService,
                intentService,
                runtime.planner(),
                runtime.workflow(),
                Runnable::run,
                () -> emitter
        );

        service.stream(
                new AuthenticatedPrincipal(
                        992L,
                        PrincipalType.ENTERPRISE,
                        "demo",
                        List.of("ENTERPRISE")
                ),
                new NanaChatRequest(
                        "诊断我的求职简历",
                        null,
                        true
                )
        );

        assertThat(emitter.eventNames).contains("plan", "error");
        assertThat(emitter.eventNames).doesNotContain("content", "done");
        assertThat(emitter.payloads)
                .anySatisfy(payload -> assertThat(payload)
                        .containsEntry("code", "NANA_TOOL_NOT_ALLOWED")
                        .containsEntry(
                                "conversationId",
                                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8"
                        ));
        verify(toolService, never()).planMany(
                any(), any(), any(), any(), any(), any()
        );
        verify(toolService).reconcileScope(
                any(),
                eq(scope),
                eq(intent)
        );
    }

    private NanaConversationService conversationService() {
        NanaConversationService service =
                mock(NanaConversationService.class);
        when(service.beginTurn(any(), any(), any(), any()))
                .thenReturn(new NanaConversationService.Turn(
                        "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8",
                        "82bd95df-f522-423b-bdb5-dc7529c6425d",
                        "25a9f3ab-bf5c-47f6-ac3f-9923b1c2a5bb",
                        true
                ));
        when(service.context(any(), any()))
                .thenReturn(List.of(new AiChatMessage(
                        "user",
                        "我该怎么规划职业？"
                )));
        return service;
    }

    private NanaToolService toolService() {
        NanaToolService service = mock(NanaToolService.class);
        when(service.plan(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(NanaToolPlan.chat());
        return service;
    }

    private RuntimeMocks runtimeMocks() {
        NanaPlannerService planner = mock(NanaPlannerService.class);
        NanaAgentPlan plan = new NanaAgentPlan(
                "完成当前用户请求",
                List.of(),
                List.of(new NanaAgentPlan.Step(
                        "respond",
                        "回答用户",
                        NanaAgentPlan.Action.RESPOND,
                        null,
                        "给出有依据的回答"
                ))
        );
        when(planner.createPlan(any(), any(), any(), any()))
                .thenReturn(plan);
        when(planner.replan(any(), any(), any(), any(), any(), any()))
                .thenReturn(plan);

        NanaWorkflowService workflow =
                mock(NanaWorkflowService.class);
        NanaWorkflowService.Run run =
                mock(NanaWorkflowService.Run.class);
        NanaWorkflowService.StepSnapshot pending =
                step("step-respond", "PENDING", "RESPOND", null);
        NanaWorkflowService.StepSnapshot running =
                step("step-respond", "RUNNING", "RESPOND", null);
        NanaWorkflowService.StepSnapshot succeeded =
                step("step-respond", "SUCCEEDED", "RESPOND", null);
        NanaWorkflowService.StepSnapshot toolRunning =
                step("step-tool", "RUNNING", "TOOL", "job_search");
        NanaWorkflowService.StepSnapshot toolSucceeded =
                step("step-tool", "SUCCEEDED", "TOOL", "job_search");
        NanaWorkflowService.WorkflowSnapshot initial =
                workflow("RUNNING", List.of(pending));
        NanaWorkflowService.WorkflowSnapshot completed =
                workflow("COMPLETED", List.of(succeeded));
        when(workflow.start(any(), any(), any(), any()))
                .thenReturn(run);
        when(workflow.snapshot(run)).thenReturn(initial);
        when(workflow.startTerminalStep(
                eq(run),
                any(),
                any()
        )).thenReturn(running);
        when(workflow.completeTerminalStep(
                eq(run),
                any(),
                any()
        )).thenReturn(succeeded);
        when(workflow.startToolStep(
                eq(run),
                any(),
                any(),
                any()
        )).thenReturn(toolRunning);
        when(workflow.finishToolStep(
                eq(run),
                any(),
                any()
        )).thenReturn(toolSucceeded);
        when(workflow.finish(eq(run), any(), any()))
                .thenReturn(completed);
        when(workflow.revise(eq(run), any(), any()))
                .thenReturn(initial);
        return new RuntimeMocks(planner, workflow);
    }

    private NanaWorkflowService.StepSnapshot step(
            String id,
            String status,
            String action,
            String toolName
    ) {
        return new NanaWorkflowService.StepSnapshot(
                id,
                1,
                id,
                1,
                "执行步骤",
                action,
                toolName,
                "步骤完成",
                status,
                "PENDING".equals(status) ? 0 : 1,
                null,
                null,
                null
        );
    }

    private NanaWorkflowService.WorkflowSnapshot workflow(
            String status,
            List<NanaWorkflowService.StepSnapshot> steps
    ) {
        return new NanaWorkflowService.WorkflowSnapshot(
                "workflow-1",
                status,
                1,
                "完成当前用户请求",
                List.of(),
                steps,
                null
        );
    }

    private record RuntimeMocks(
            NanaPlannerService planner,
            NanaWorkflowService workflow
    ) {
    }

    private static final class RecordingEmitter extends SseEmitter {

        private final List<String> eventNames = new ArrayList<>();
        private final List<Map<String, Object>> payloads =
                new ArrayList<>();
        private boolean completed;

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            for (var item : builder.build()) {
                Object data = item.getData();
                if (data instanceof String text
                        && text.startsWith("event:")) {
                    String eventName = text.substring("event:".length());
                    int lineBreak = eventName.indexOf('\n');
                    eventNames.add((lineBreak >= 0
                            ? eventName.substring(0, lineBreak)
                            : eventName).trim());
                }
                if (data instanceof Map<?, ?> map) {
                    Map<String, Object> payload = new java.util.LinkedHashMap<>();
                    map.forEach((key, value) ->
                            payload.put(String.valueOf(key), value));
                    payloads.add(payload);
                }
            }
        }

        @Override
        public void complete() {
            completed = true;
        }
    }
}
