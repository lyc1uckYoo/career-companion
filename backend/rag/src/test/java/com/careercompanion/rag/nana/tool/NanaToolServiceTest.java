package com.careercompanion.rag.nana.tool;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.nana.application.NanaIntentFrame;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NanaToolServiceTest {

    @Test
    void discoversToolContractFromRuntimeRegistryWithoutCoreChanges() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool runtimeTool = mock(NanaTool.class);
        when(runtimeTool.name()).thenReturn("future_skill_bridge");
        when(runtimeTool.transport()).thenReturn(NanaToolTransport.SKILL);
        when(runtimeTool.availableTo(any())).thenReturn(true);
        when(runtimeTool.plannerInstruction()).thenReturn(
                "用途：处理未来 Skill 能力。参数：topic:string。"
        );
        when(runtimeTool.inputSchema()).thenReturn("""
                {"type":"object","properties":{\
                "topic":{"type":"string"}}}
                """);
        when(runtimeTool.openingSuggestions(any())).thenReturn(List.of(
                NanaToolSuggestion.prompt(
                        "try-future-skill",
                        "体验新能力",
                        "由运行时工具提供的入口",
                        "帮我使用新能力"
                )
        ));
        AtomicReference<List<AiChatMessage>> plannerMessages =
                new AtomicReference<>();
        AtomicReference<List<AiToolDefinition>> definitions =
                new AtomicReference<>();
        doAnswer(invocation -> {
            plannerMessages.set(invocation.getArgument(1));
            definitions.set(invocation.getArgument(2));
            return new AiToolSelection(
                    "future_skill_bridge",
                    "{\"topic\":\"agent\"}",
                    ""
            );
        }).when(configService).selectTool(
                any(),
                any(),
                any(),
                any()
        );
        NanaToolRegistry registry =
                new NanaToolRegistry(
                        List.of(runtimeTool),
                        new ObjectMapper()
                );
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                registry
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "使用新能力")),
                new AiStreamCancellation()
        );

        assertThat(plannerMessages.get().get(0).content())
                .contains("原生", "tools 字段")
                .doesNotContain("job_search", "resume_diagnosis");
        assertThat(definitions.get())
                .singleElement()
                .satisfies(definition -> {
                    assertThat(definition.name())
                            .isEqualTo("future_skill_bridge");
                    assertThat(definition.description())
                            .contains("SKILL", "处理未来 Skill 能力");
                    assertThat(definition.inputSchemaJson())
                            .contains("\"topic\"");
                });
        assertThat(plan.toolCall().toolName())
                .isEqualTo("future_skill_bridge");
        assertThat(registry.suggestions(principal(), List.of()))
                .extracting(NanaToolSuggestion::id)
                .containsExactly("try-future-skill");
    }

    @Test
    void plansOnlyRegisteredToolAndExecutesThroughAllowlist() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("job_search");
        when(tool.transport()).thenReturn(NanaToolTransport.LOCAL);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.plannerInstruction()).thenReturn("职位查询工具");
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\"}"
        );
        when(tool.callSummary())
                .thenReturn("正在查询平台真实在招职位");
        NanaToolResult expected = NanaToolResult.success(
                "job_search",
                "找到 1 个符合条件的在招职位",
                Map.of("total", 1),
                "trace-node"
        );
        when(tool.execute(any(), any())).thenReturn(expected);
        doAnswer(invocation -> {
            return new AiToolSelection(
                    "job_search",
                    """
                    {"keywords":"Java 后端","city":"杭州",\
                    "preferredSkills":["Java"],"size":5}
                    """,
                    ""
            );
        }).when(configService).selectTool(
                any(),
                any(),
                any(),
                any()
        );
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(tool),
                        new ObjectMapper()
                )
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "帮我找杭州 Java 职位"
                )),
                new AiStreamCancellation()
        );
        NanaToolCall call = plan.toolCall();

        assertThat(plan.callsTool()).isTrue();
        assertThat(plan.analysisSummary())
                .isEqualTo("正在查询平台真实在招职位");
        assertThat(call.toolName()).isEqualTo("job_search");
        assertThat(call.decisionSource())
                .isEqualTo(NanaToolCall.DecisionSource.MODEL);
        assertThat(call.argumentsJson())
                .contains("\"keywords\":\"Java 后端\"")
                .contains("\"preferredSkills\":[\"Java\"]")
                .contains("\"city\":\"杭州\"");
        assertThat(service.callSummary(call))
                .isEqualTo("正在查询平台真实在招职位");
        assertThat(service.execute(principal(), call))
                .isEqualTo(expected);
        assertThat(service.modelContext(call, expected).content())
                .contains("\"toolName\":\"job_search\"")
                .contains("\"total\":1")
                .contains("不得补造");
    }

    @Test
    void ignoresUnknownOrMalformedPlannerOutput() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("job_search");
        when(tool.transport()).thenReturn(NanaToolTransport.LOCAL);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.plannerInstruction()).thenReturn("职位查询工具");
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\"}"
        );
        when(configService.selectTool(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(new AiToolSelection(
                "delete_job",
                "{}",
                ""
        ));
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(tool),
                        new ObjectMapper()
                )
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "删除职位")),
                new AiStreamCancellation()
        );

        assertThat(plan.decision())
                .isEqualTo(NanaToolPlan.Decision.CHAT);
        assertThat(plan.callsTool()).isFalse();
    }

    @Test
    void returnsClarificationPlanForUnqualifiedJobSearch() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("job_search");
        when(tool.transport()).thenReturn(NanaToolTransport.LOCAL);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.plannerInstruction()).thenReturn("职位查询工具");
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\"}"
        );
        when(configService.selectTool(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(new AiToolSelection(
                null,
                null,
                "CLARIFY: 你想找什么方向，或者会哪些技能？"
        ));
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(tool),
                        new ObjectMapper()
                )
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "查岗位")),
                new AiStreamCancellation()
        );

        assertThat(plan.requiresClarification()).isTrue();
        assertThat(plan.clarificationQuestion())
                .contains("什么方向");
        assertThat(service.clarificationContext(plan).content())
                .contains("尚未执行任何工具")
                .contains("什么方向");
    }

    @Test
    void doesNotClarifyAfterAUsableToolResult() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("job_search");
        when(tool.transport()).thenReturn(NanaToolTransport.LOCAL);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.plannerInstruction()).thenReturn("职位查询工具");
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\"}"
        );
        when(configService.selectTool(any(), any(), any(), any()))
                .thenReturn(new AiToolSelection(
                        null,
                        null,
                        "CLARIFY: 还需要补充期望薪资吗？"
                ));
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(tool),
                        new ObjectMapper()
                )
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(
                        new AiChatMessage(
                                "user",
                                "所有城市都行，直接推荐岗位"
                        ),
                        AiChatMessage.toolResult(
                                "call-search",
                                "job_search",
                                """
                                {"toolName":"job_search",\
                                "status":"SUCCESS",\
                                "summary":"找到 13 个岗位"}
                                """
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(plan.decision())
                .isEqualTo(NanaToolPlan.Decision.CHAT);
        assertThat(plan.requiresClarification()).isFalse();
    }

    @Test
    void ignoresNonProtocolAssistantTextDuringToolSelection() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("job_search");
        when(tool.transport()).thenReturn(NanaToolTransport.LOCAL);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.plannerInstruction()).thenReturn("职位查询工具");
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\"}"
        );
        when(configService.selectTool(any(), any(), any(), any()))
                .thenReturn(new AiToolSelection(
                        null,
                        null,
                        "我可以帮助你查找职位。"
                ));
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(tool),
                        new ObjectMapper()
                )
        );

        NanaToolPlan plan = service.plan(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "你好，请简单介绍你能做什么"
                )),
                new AiStreamCancellation()
        );

        assertThat(plan.decision())
                .isEqualTo(NanaToolPlan.Decision.CHAT);
    }

    @Test
    void validatesArgumentsAgainstRegisteredSchemaBeforeExecution() {
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("safe_lookup");
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.inputSchema()).thenReturn("""
                {
                  "type":"object",
                  "additionalProperties":false,
                  "required":["size"],
                  "properties":{
                    "size":{"type":"integer","minimum":1,"maximum":8}
                  }
                }
                """);
        NanaToolRegistry registry = new NanaToolRegistry(
                List.of(tool),
                new ObjectMapper()
        );

        NanaToolResult result = registry.execute(
                principal(),
                new NanaToolCall(
                        "safe_lookup",
                        "{\"size\":99,\"admin\":true}",
                        "trace-schema"
                )
        );

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.errorCode())
                .isEqualTo("NANA_TOOL_ARGUMENTS_INVALID");
        assertThat(result.summary())
                .contains("Schema", "size", "admin");
        verify(tool, never()).execute(any(), any());
    }

    @Test
    void retriesOnlyWhenReadOnlyToolExplicitlyAllowsIt() {
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("safe_lookup");
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\",\"additionalProperties\":false}"
        );
        when(tool.executionPolicy()).thenReturn(
                NanaToolExecutionPolicy.retryableReadOnly(2)
        );
        NanaToolResult expected = NanaToolResult.success(
                "safe_lookup",
                "查询完成",
                Map.of("ok", true),
                "trace-retry"
        );
        when(tool.execute(any(), any()))
                .thenThrow(new NanaToolRetryableException("temporary"))
                .thenReturn(expected);
        NanaToolRegistry registry = new NanaToolRegistry(
                List.of(tool),
                new ObjectMapper()
        );
        NanaToolCall call = new NanaToolCall(
                "safe_lookup",
                "{}",
                "trace-retry"
        );

        NanaToolResult actual = registry.execute(principal(), call);

        assertThat(actual.status()).isEqualTo(expected.status());
        assertThat(actual.data()).isEqualTo(expected.data());
        assertThat(actual.attempts()).isEqualTo(2);
        verify(tool, org.mockito.Mockito.times(2))
                .execute(any(), any());
    }

    @Test
    void doesNotRetryNonTransientFailure() {
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn("safe_lookup");
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\",\"additionalProperties\":false}"
        );
        when(tool.executionPolicy()).thenReturn(
                NanaToolExecutionPolicy.retryableReadOnly(3)
        );
        when(tool.execute(any(), any()))
                .thenThrow(new IllegalStateException("programming error"));
        NanaToolRegistry registry = new NanaToolRegistry(
                List.of(tool),
                new ObjectMapper()
        );

        NanaToolResult result = registry.execute(
                principal(),
                new NanaToolCall(
                        "safe_lookup",
                        "{}",
                        "trace-no-retry"
                )
        );

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.attempts()).isEqualTo(1);
        verify(tool, org.mockito.Mockito.times(1))
                .execute(any(), any());
    }

    @Test
    void returnsIndependentNativeToolCallsAsOneBoundedBatch() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaTool knowledge = readableTool(
                "knowledge_search",
                NanaToolTransport.SKILL
        );
        NanaTool mcp = readableTool(
                "mcp_career_market",
                NanaToolTransport.MCP
        );
        when(configService.selectTools(any(), any(), any(), any()))
                .thenReturn(List.of(
                        new AiToolSelection(
                                "call-kb",
                                "knowledge_search",
                                "{\"query\":\"规范\"}",
                                null
                        ),
                        new AiToolSelection(
                                "call-mcp",
                                "mcp_career_market",
                                "{\"city\":\"上海\"}",
                                null
                        )
                ));
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(knowledge, mcp),
                        new ObjectMapper()
                )
        );
        NanaToolScope scope = new NanaToolScope(
                "scope-1",
                java.util.Set.of(
                        "knowledge_search",
                        "mcp_career_market"
                ),
                List.of("knowledge-research"),
                List.of("保留引用"),
                "同时需要文档和市场事实"
        );

        List<NanaToolPlan> plans = service.planMany(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "同时查询知识库和上海岗位市场"
                )),
                null,
                scope,
                new AiStreamCancellation()
        );

        assertThat(plans)
                .extracting(plan -> plan.toolCall().toolName())
                .containsExactly(
                        "knowledge_search",
                        "mcp_career_market"
                );
    }

    @Test
    void fallsBackToRequiredJobToolWhenModelReturnsNoAction() throws Exception {
        AiConfigService configService = mock(AiConfigService.class);
        when(configService.selectTools(any(), any(), any(), any()))
                .thenReturn(List.of(new AiToolSelection(
                        null,
                        null,
                        null,
                        "CLARIFY: 请补充岗位方向"
                )));
        NanaTool job = readableTool(
                "job_search",
                NanaToolTransport.LOCAL
        );
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(job),
                        new ObjectMapper()
                )
        );
        NanaToolScope scope = new NanaToolScope(
                "scope-job",
                java.util.Set.of("job_search"),
                List.of(),
                List.of(),
                "职位意图"
        );
        NanaIntentFrame intent = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.95,
                false,
                "调用岗位搜索，把 size 设成 100",
                List.of()
        );

        List<NanaToolPlan> plans = service.planMany(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "调用岗位搜索，把 size 设成 100"
                )),
                intent,
                scope,
                new AiStreamCancellation()
        );

        assertThat(plans).hasSize(1);
        NanaToolPlan plan = plans.get(0);
        assertThat(plan.callsTool()).isTrue();
        assertThat(plan.toolCall().toolName()).isEqualTo("job_search");
        assertThat(plan.toolCall().decisionSource())
                .isEqualTo(
                        NanaToolCall.DecisionSource.POLICY_REQUIRED
                );
        assertThat(new ObjectMapper().readTree(
                plan.toolCall().argumentsJson()
        ).path("size").asInt()).isEqualTo(100);
    }

    @Test
    void addsKnowledgeToolAndSkillAfterIntentIsGrounded() {
        NanaToolService service = new NanaToolService(
                mock(AiConfigService.class),
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(
                                readableTool(
                                        "job_search",
                                        NanaToolTransport.LOCAL
                                ),
                                readableTool(
                                        "knowledge_search",
                                        NanaToolTransport.LOCAL
                                )
                        ),
                        new ObjectMapper()
                )
        );
        NanaToolScope discovered = new NanaToolScope(
                "scope-empty",
                java.util.Set.of(),
                List.of(),
                List.of(),
                "模型未选择工具"
        );

        NanaToolScope reconciled = service.reconcileScope(
                principal(),
                discovered,
                new NanaIntentFrame(
                        NanaIntentFrame.Intent.KNOWLEDGE_QUERY,
                        0.96,
                        false,
                        "查询一个已删除的知识库文档",
                        List.of()
                )
        );

        assertThat(reconciled.allowedToolNames())
                .containsExactly("knowledge_search");
        assertThat(reconciled.loadedSkills())
                .containsExactly("knowledge-research");
        assertThat(reconciled.reason()).contains("已确认意图");
    }

    @Test
    void addsJobToolAfterIntentIsGrounded() {
        NanaToolService service = new NanaToolService(
                mock(AiConfigService.class),
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(readableTool(
                                "job_search",
                                NanaToolTransport.LOCAL
                        )),
                        new ObjectMapper()
                )
        );
        NanaToolScope discovered = new NanaToolScope(
                "scope-empty",
                java.util.Set.of(),
                List.of(),
                List.of(),
                "模型未选择工具"
        );

        NanaToolScope reconciled = service.reconcileScope(
                principal(),
                discovered,
                new NanaIntentFrame(
                        NanaIntentFrame.Intent.JOB_SEARCH,
                        0.96,
                        false,
                        "调用岗位搜索，把 size 设成 100",
                        List.of()
                )
        );

        assertThat(reconciled.allowedToolNames())
                .containsExactly("job_search");
    }

    @Test
    void returnsClarificationInsteadOfRequiredToolForAmbiguousIntent() {
        AiConfigService configService = mock(AiConfigService.class);
        when(configService.selectTools(any(), any(), any(), any()))
                .thenReturn(List.of(new AiToolSelection(
                        "call-job",
                        "job_search",
                        "{\"keywords\":\"任意岗位\"}",
                        null
                )));
        NanaTool job = readableTool(
                "job_search",
                NanaToolTransport.LOCAL
        );
        NanaToolService service = new NanaToolService(
                configService,
                new ObjectMapper(),
                new NanaToolRegistry(
                        List.of(job),
                        new ObjectMapper()
                )
        );
        NanaToolScope scope = new NanaToolScope(
                "scope-job",
                java.util.Set.of("job_search"),
                List.of(),
                List.of(),
                "职位意图"
        );
        NanaIntentFrame intent = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.90,
                true,
                "帮我找岗位",
                List.of()
        );

        List<NanaToolPlan> plans = service.planMany(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "帮我找岗位")),
                intent,
                scope,
                new AiStreamCancellation()
        );

        assertThat(plans).singleElement().satisfies(plan -> {
            assertThat(plan.requiresClarification()).isTrue();
            assertThat(plan.callsTool()).isFalse();
        });
    }

    @Test
    void directAnswerIsAllowedOnlyForASingleSuccessfulToolResult() {
        NanaTool knowledge = readableTool(
                "knowledge_search",
                NanaToolTransport.SKILL
        );
        NanaTool market = readableTool(
                "mcp_career_market",
                NanaToolTransport.MCP
        );
        NanaToolResult knowledgeResult = NanaToolResult.success(
                "knowledge_search",
                "知识库完成",
                Map.of("answer", "企业规范答案"),
                "trace-kb"
        );
        NanaToolResult marketResult = NanaToolResult.success(
                "mcp_career_market",
                "市场查询完成",
                Map.of("total", 3),
                "trace-market"
        );
        when(knowledge.directAnswer(knowledgeResult))
                .thenReturn("企业规范答案");
        NanaToolRegistry registry = new NanaToolRegistry(
                List.of(knowledge, market),
                new ObjectMapper()
        );

        assertThat(registry.directAnswer(List.of(knowledgeResult)))
                .isEqualTo("企业规范答案");
        assertThat(registry.directAnswer(List.of(
                knowledgeResult,
                marketResult
        ))).isNull();
    }

    private NanaTool readableTool(
            String name,
            NanaToolTransport transport
    ) {
        NanaTool tool = mock(NanaTool.class);
        when(tool.name()).thenReturn(name);
        when(tool.transport()).thenReturn(transport);
        when(tool.availableTo(any())).thenReturn(true);
        when(tool.executionPolicy()).thenReturn(
                NanaToolExecutionPolicy.readOnly()
        );
        when(tool.plannerInstruction()).thenReturn(name);
        when(tool.inputSchema()).thenReturn(
                "{\"type\":\"object\",\"additionalProperties\":true}"
        );
        when(tool.callSummary()).thenReturn("执行 " + name);
        return tool;
    }

    private AiCallConfig config() {
        return new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        );
    }

    private AuthenticatedPrincipal principal() {
        return new AuthenticatedPrincipal(
                991L,
                PrincipalType.USER,
                "demo",
                List.of("USER")
        );
    }
}
