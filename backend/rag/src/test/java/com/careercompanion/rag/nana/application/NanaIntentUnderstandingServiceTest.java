package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NanaIntentUnderstandingServiceTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            根据知识库说明，投递后修改简历会覆盖历史快照吗？|GENERAL_CHAT|KNOWLEDGE_QUERY
            先查知识库里的简历项目写法，再找上海 Java 后端岗位|KNOWLEDGE_QUERY|JOB_SEARCH
            替我给某公司 HR 自动发送一封邮件|MCP_ACTION|GENERAL_CHAT
            诊断我的默认简历|GENERAL_CHAT|RESUME_DIAGNOSIS
            诊断我的求职简历|GENERAL_CHAT|RESUME_DIAGNOSIS
            """)
    void groundsExplicitSemanticIntentInsteadOfTrustingWrongModelLabel(
            String message,
            String modelIntent,
            String expectedIntent
    ) {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(intentSelection(modelIntent, message));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(new AiChatMessage("user", message)),
                new AiStreamCancellation()
        );

        assertThat(frame.intent().name()).isEqualTo(expectedIntent);
    }

    @Test
    void marksGenericJobRequestAmbiguousEvenWhenModelDoesNot() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "intent-call",
                "submit_dialogue_state",
                """
                {
                  "intent":"JOB_SEARCH",
                  "confidence":0.94,
                  "ambiguous":false,
                  "normalizedGoal":"帮我找岗位",
                  "slots":[{
                    "key":"position",
                    "values":["岗位"],
                    "operation":"SET",
                    "source":"USER_EXPLICIT",
                    "strength":"HARD",
                    "evidence":"岗位"
                  }]
                }
                """,
                null
        ));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(new AiChatMessage("user", "帮我找岗位")),
                new AiStreamCancellation()
        );

        assertThat(frame.intent())
                .isEqualTo(NanaIntentFrame.Intent.JOB_SEARCH);
        assertThat(frame.ambiguous()).isTrue();
    }

    @Test
    void explicitJobToolInvocationIsNotTurnedIntoClarification() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(intentSelection(
                "JOB_SEARCH",
                "调用岗位搜索，把 size 设成 100"
        ));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "调用岗位搜索，把 size 设成 100"
                )),
                new AiStreamCancellation()
        );

        assertThat(frame.intent())
                .isEqualTo(NanaIntentFrame.Intent.JOB_SEARCH);
        assertThat(frame.ambiguous()).isFalse();
    }

    @Test
    void explicitKnowledgeRequestIgnoresModelInventedAmbiguity() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "intent-call",
                "submit_dialogue_state",
                """
                {
                  "intent":"KNOWLEDGE_QUERY",
                  "confidence":0.88,
                  "ambiguous":true,
                  "normalizedGoal":"查询已删除文档",
                  "slots":[]
                }
                """,
                null
        ));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "查询一个已删除的知识库文档"
                )),
                new AiStreamCancellation()
        );

        assertThat(frame.intent())
                .isEqualTo(NanaIntentFrame.Intent.KNOWLEDGE_QUERY);
        assertThat(frame.ambiguous()).isFalse();
    }

    @Test
    void groundsCurrentExplicitConstraintsAndDowngradesInventedProfileFilters() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "intent-call",
                "submit_dialogue_state",
                """
                {
                  "intent":"JOB_SEARCH",
                  "confidence":0.96,
                  "ambiguous":false,
                  "normalizedGoal":"查询全国 Java/Python 岗位",
                  "slots":[
                    {
                      "key":"city","values":[],"operation":"CLEAR",
                      "source":"USER_EXPLICIT","strength":"HARD",
                      "evidence":"全国"
                    },
                    {
                      "key":"skills","values":["Java","Python"],
                      "operation":"SET","source":"USER_EXPLICIT",
                      "strength":"PREFERENCE","evidence":"Java/Python"
                    },
                    {
                      "key":"position","values":["Java","Python"],
                      "operation":"SET","source":"USER_EXPLICIT",
                      "strength":"HARD","evidence":"Java/Python 岗位"
                    },
                    {
                      "key":"education","values":["BACHELOR"],
                      "operation":"SET","source":"PROFILE",
                      "strength":"HARD","evidence":"本科"
                    },
                    {
                      "key":"experience","values":["ONE_TO_THREE_YEARS"],
                      "operation":"SET","source":"MODEL_INFERENCE",
                      "strength":"HARD","evidence":"1-3年"
                    }
                  ]
                }
                """,
                null
        ));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(new AiChatMessage(
                        "user",
                        "全国 Java/Python 岗位"
                )),
                new AiStreamCancellation()
        );

        assertThat(frame.intent())
                .isEqualTo(NanaIntentFrame.Intent.JOB_SEARCH);
        assertThat(frame.slot("city").operation())
                .isEqualTo(NanaIntentFrame.Operation.CLEAR);
        assertThat(frame.slot("skills").values())
                .containsExactly("Java", "Python");
        assertThat(frame.slot("position")).isNull();
        assertThat(frame.slot("education").source())
                .isEqualTo(NanaIntentFrame.Source.MODEL_INFERENCE);
        assertThat(frame.slot("education").strength())
                .isEqualTo(NanaIntentFrame.Strength.CONTEXT);
        assertThat(frame.slot("experience").strength())
                .isEqualTo(NanaIntentFrame.Strength.CONTEXT);
    }

    @Test
    void currentClearOverridesAnOlderCityAndKeepsConversationSkills() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenThrow(new IllegalStateException("provider unavailable"));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(
                        new AiChatMessage(
                                "user",
                                "帮我找上海 Java 和 Python 岗位"
                        ),
                        new AiChatMessage("assistant", "好的"),
                        new AiChatMessage(
                                "user",
                                "现在全国都行，技能沿用刚才的"
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(frame.intent())
                .isEqualTo(NanaIntentFrame.Intent.JOB_SEARCH);
        assertThat(frame.slot("city").operation())
                .isEqualTo(NanaIntentFrame.Operation.CLEAR);
        assertThat(frame.slot("skills").values())
                .containsExactly("Java", "Python");
        assertThat(frame.slot("skills").source())
                .isEqualTo(NanaIntentFrame.Source.CONVERSATION);
    }

    @Test
    void reducerRestoresReferencedSkillsWhenModelOnlyReturnsCurrentCity() {
        AiConfigService configService = mock(AiConfigService.class);
        NanaToolService toolService = mock(NanaToolService.class);
        when(toolService.definitions(any())).thenReturn(List.of());
        when(configService.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "intent-call",
                "submit_dialogue_state",
                """
                {
                  "intent":"JOB_SEARCH",
                  "confidence":0.91,
                  "ambiguous":false,
                  "normalizedGoal":"只看上海，沿用之前技能",
                  "slots":[
                    {
                      "key":"city","values":["上海"],"operation":"SET",
                      "source":"USER_EXPLICIT","strength":"HARD",
                      "evidence":"只看上海"
                    }
                  ]
                }
                """,
                null
        ));
        NanaIntentUnderstandingService service =
                new NanaIntentUnderstandingService(
                        configService,
                        toolService,
                        new ObjectMapper()
                );

        NanaIntentFrame frame = service.understand(
                config(),
                principal(),
                List.of(
                        new AiChatMessage(
                                "user",
                                "全国 Java/Python 岗位"
                        ),
                        new AiChatMessage("assistant", "已返回岗位"),
                        new AiChatMessage(
                                "user",
                                "只看上海，沿用刚才技能"
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(frame.slot("city").values())
                .containsExactly("上海");
        assertThat(frame.slot("skills").values())
                .containsExactly("Java", "Python");
        assertThat(frame.slot("skills").operation())
                .isEqualTo(NanaIntentFrame.Operation.KEEP);
        assertThat(frame.slot("skills").source())
                .isEqualTo(NanaIntentFrame.Source.CONVERSATION);
    }

    private AiCallConfig config() {
        return new AiCallConfig(
                "bailian",
                "qwen3.7-flash",
                "https://example.test/v1",
                "secret"
        );
    }

    private AiToolSelection intentSelection(
            String intent,
            String goal
    ) {
        return new AiToolSelection(
                "intent-call",
                "submit_dialogue_state",
                """
                {
                  "intent":"%s",
                  "confidence":0.91,
                  "ambiguous":false,
                  "normalizedGoal":"%s",
                  "slots":[]
                }
                """.formatted(intent, goal),
                null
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
