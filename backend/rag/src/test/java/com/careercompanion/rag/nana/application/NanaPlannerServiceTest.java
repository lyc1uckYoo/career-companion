package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NanaPlannerServiceTest {

    @Test
    void createsStructuredPlanAndPreservesExplicitConstraints() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of(
                new AiToolDefinition(
                        "resume_profile",
                        "读取本人求职画像",
                        "{\"type\":\"object\"}"
                ),
                new AiToolDefinition(
                        "job_search",
                        "查询真实职位",
                        "{\"type\":\"object\"}"
                )
        ));
        when(configService.selectTool(
                any(),
                any(),
                any(),
                isNull(),
                anyInt(),
                any()
        )).thenReturn(new AiToolSelection(
                "plan-call",
                "submit_agent_plan",
                """
                {
                  "goal":"推荐全国 Java 和 Python 真实岗位",
                  "constraints":[
                    {
                      "name":"城市",
                      "value":"不限",
                      "source":"用户明确声明"
                    },
                    {
                      "name":"技能",
                      "value":"Java、Python",
                      "source":"当前会话"
                    }
                  ],
                  "steps":[
                    {
                      "stepKey":"profile",
                      "title":"读取求职画像",
                      "action":"TOOL",
                      "toolName":"resume_profile",
                      "successCriteria":"得到受控画像"
                    },
                    {
                      "stepKey":"search",
                      "title":"查询真实岗位",
                      "action":"TOOL",
                      "toolName":"job_search",
                      "successCriteria":"返回可见岗位"
                    },
                    {
                      "stepKey":"answer",
                      "title":"汇总推荐",
                      "action":"RESPOND",
                      "successCriteria":"说明匹配依据"
                    }
                  ]
                }
                """,
                null
        ));
        NanaPlannerService service = new NanaPlannerService(
                configService,
                toolService,
                new ObjectMapper()
        );

        NanaAgentPlan plan = service.createPlan(
                config(),
                principal(),
                List.of(
                        new AiChatMessage("user", "我会 Java 和 Python"),
                        new AiChatMessage(
                                "user",
                                "所有城市都行，直接推荐岗位"
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(plan.goal()).contains("Java", "Python");
        assertThat(plan.constraints())
                .extracting(NanaAgentPlan.Constraint::value)
                .containsExactly("不限", "Java、Python");
        assertThat(plan.steps())
                .extracting(NanaAgentPlan.Step::toolName)
                .containsExactly("resume_profile", "job_search", null);
        assertThat(plan.contextSummary())
                .contains("城市=不限", "技能=Java、Python")
                .contains("不得为了可选字段重复提问");
        assertThat(plan.plannerSource())
                .isEqualTo(NanaAgentPlan.PlannerSource.NATIVE);
    }

    @Test
    void rejectsInventedToolAndAddsTerminalResponse() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of(
                new AiToolDefinition(
                        "job_search",
                        "查询真实职位",
                        "{\"type\":\"object\"}"
                )
        ));
        when(configService.selectTool(
                any(),
                any(),
                any(),
                isNull(),
                anyInt(),
                any()
        ))
                .thenReturn(new AiToolSelection(
                        "plan-call",
                        "submit_agent_plan",
                        """
                        {
                          "goal":"查询岗位",
                          "constraints":[],
                          "steps":[
                            {
                              "stepKey":"invented",
                              "title":"调用不存在能力",
                              "action":"TOOL",
                              "toolName":"delete_everything",
                              "successCriteria":"完成"
                            },
                            {
                              "stepKey":"search",
                              "title":"查询职位",
                              "action":"TOOL",
                              "toolName":"job_search",
                              "successCriteria":"返回职位"
                            }
                          ]
                        }
                        """,
                        null
                ));
        NanaPlannerService service = new NanaPlannerService(
                configService,
                toolService,
                new ObjectMapper()
        );

        NanaAgentPlan plan = service.createPlan(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "查询岗位")),
                new AiStreamCancellation()
        );

        assertThat(plan.steps())
                .noneMatch(step ->
                        "delete_everything".equals(step.toolName()))
                .anyMatch(step ->
                        step.action() == NanaAgentPlan.Action.RESPOND);
        assertThat(plan.plannerSource())
                .isEqualTo(
                        NanaAgentPlan.PlannerSource.POLICY_REPAIRED
                );
    }

    @Test
    void buildsARegisteredFallbackWhenProviderSkipsPlanTool() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of(
                new AiToolDefinition(
                        "resume_profile",
                        "读取本人求职画像",
                        "{\"type\":\"object\"}"
                ),
                new AiToolDefinition(
                        "job_search",
                        "查询真实职位",
                        "{\"type\":\"object\"}"
                )
        ));
        when(configService.selectTool(
                any(),
                any(),
                any(),
                isNull(),
                anyInt(),
                any()
        )).thenReturn(new AiToolSelection(
                null,
                null,
                "无法调用计划函数"
        ));
        NanaPlannerService service = new NanaPlannerService(
                configService,
                toolService,
                new ObjectMapper()
        );

        NanaAgentPlan plan = service.createPlan(
                config(),
                principal(),
                List.of(
                        new AiChatMessage(
                                "user",
                                "我会 Java 和 Python，所有城市都行，直接推荐岗位"
                        ),
                        new AiChatMessage(
                                "assistant",
                                "已返回第一轮岗位"
                        ),
                        new AiChatMessage(
                                "user",
                                "优先看上海，沿用刚才的技能条件"
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(plan.constraints())
                .extracting(NanaAgentPlan.Constraint::value)
                .containsExactly("上海", "Java、Python");
        assertThat(plan.steps())
                .extracting(NanaAgentPlan.Step::toolName)
                .containsExactly(
                        "job_search",
                        null
                );
        assertThat(plan.steps().get(1).action())
                .isEqualTo(NanaAgentPlan.Action.RESPOND);
        assertThat(plan.plannerSource())
                .isEqualTo(NanaAgentPlan.PlannerSource.FALLBACK);
        assertThat(plan.plannerFallbackReason())
                .isEqualTo("PLAN_TOOL_MISSING");
    }

    @Test
    void ambiguousJobIntentPlansClarificationWithoutCallingTools() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of(
                new AiToolDefinition(
                        "job_search",
                        "查询真实职位",
                        "{\"type\":\"object\"}"
                )
        ));
        when(configService.selectTool(
                any(),
                any(),
                any(),
                isNull(),
                anyInt(),
                any()
        )).thenReturn(new AiToolSelection(
                "plan-call",
                "submit_agent_plan",
                """
                {
                  "goal":"帮用户找岗位",
                  "constraints":[],
                  "steps":[
                    {
                      "stepKey":"search",
                      "title":"查询职位",
                      "action":"TOOL",
                      "toolName":"job_search",
                      "successCriteria":"返回职位"
                    },
                    {
                      "stepKey":"answer",
                      "title":"回答用户",
                      "action":"RESPOND",
                      "successCriteria":"给出岗位"
                    }
                  ]
                }
                """,
                null
        ));
        NanaPlannerService service = new NanaPlannerService(
                configService,
                toolService,
                new ObjectMapper()
        );
        NanaIntentFrame intent = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.91,
                true,
                "帮我找岗位",
                List.of()
        );

        NanaAgentPlan plan = service.createPlan(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "帮我找岗位")),
                intent,
                new AiStreamCancellation()
        );

        assertThat(plan.steps())
                .noneMatch(step ->
                        step.action() == NanaAgentPlan.Action.TOOL)
                .singleElement()
                .satisfies(step -> assertThat(step.action())
                        .isEqualTo(NanaAgentPlan.Action.CLARIFY));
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
