package com.careercompanion.rag.nana.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.rag.nana.persistence.NanaConversationMapper;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.careercompanion.rag.nana.tool.NanaToolSuggestion;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NanaConversationServiceTest {

    @Test
    void createsConversationAndDurableTurnForCurrentPrincipal() {
        NanaConversationMapper mapper = mock(NanaConversationMapper.class);
        NanaConversationService service =
                service(mapper);

        NanaConversationService.Turn turn = service.beginTurn(
                principal(),
                null,
                "这是一个超过三十个字符时也应该生成稳定标题的职业规划问题，用于验证截断",
                "trace-1"
        );

        assertThat(turn.conversationId()).isNotBlank();
        assertThat(turn.userMessageId()).isNotBlank();
        assertThat(turn.assistantMessageId()).isNotBlank();
        assertThat(turn.newConversation()).isTrue();
        ArgumentCaptor<String> title = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertConversation(
                eq(turn.conversationId()),
                eq(PrincipalType.USER),
                eq(991L),
                title.capture(),
                any()
        );
        assertThat(title.getValue().codePointCount(
                0,
                title.getValue().length()
        )).isLessThanOrEqualTo(31);
        verify(mapper).insertMessage(
                eq(turn.userMessageId()),
                eq(turn.conversationId()),
                eq("user"),
                any(),
                eq(""),
                eq("COMPLETE"),
                eq("trace-1"),
                any()
        );
        verify(mapper).insertMessage(
                eq(turn.assistantMessageId()),
                eq(turn.conversationId()),
                eq("assistant"),
                eq(""),
                eq(""),
                eq("STREAMING"),
                eq("trace-1"),
                any()
        );
    }

    @Test
    void normalizesAndStoresModelGeneratedTitleForCurrentPrincipal() {
        NanaConversationMapper mapper = mock(NanaConversationMapper.class);
        NanaConversationService service =
                service(mapper);

        service.updateGeneratedTitle(
                principal(),
                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8",
                "```markdown\n## 标题：Java 后端职业规划。\n```"
        );

        verify(mapper).updateConversationTitle(
                eq("caad1fdf-be4e-4b0e-855b-a7d703bdb2e8"),
                eq(PrincipalType.USER),
                eq(991L),
                eq("Java 后端职业规划"),
                any()
        );
    }

    @Test
    void refusesConversationOwnedByAnotherPrincipal() {
        NanaConversationMapper mapper = mock(NanaConversationMapper.class);
        NanaConversationService service =
                service(mapper);
        when(mapper.countOwnedConversation(
                any(),
                any(),
                anyLong()
        )).thenReturn(0L);

        assertThatThrownBy(() -> service.beginTurn(
                principal(),
                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8",
                "继续上次的话题",
                "trace-2"
        ))
                .isInstanceOf(ApiException.class)
                .extracting(exception ->
                        ((ApiException) exception).code())
                .isEqualTo("NANA_CONVERSATION_NOT_FOUND");
    }

    @Test
    void loadsOnlyControlledRecentContextInChronologicalOrder() {
        NanaConversationMapper mapper = mock(NanaConversationMapper.class);
        NanaConversationService service =
                service(mapper);
        when(mapper.countOwnedConversation(
                any(),
                any(),
                anyLong()
        )).thenReturn(1L);
        when(mapper.findRecentContext(any(), eq(16)))
                .thenReturn(List.of(
                        new NanaConversationMapper.ContextMessage(
                                "user",
                                "我想做 Java 后端"
                        ),
                        new NanaConversationMapper.ContextMessage(
                                "assistant",
                                "可以先明确目标城市。"
                        ),
                        new NanaConversationMapper.ContextMessage(
                                "user",
                                "优先杭州"
                        )
                ));

        var context = service.context(
                principal(),
                "caad1fdf-be4e-4b0e-855b-a7d703bdb2e8"
        );

        assertThat(context)
                .extracting(message -> message.role() + ":" + message.content())
                .containsExactly(
                        "user:我想做 Java 后端",
                        "assistant:可以先明确目标城市。",
                        "user:优先杭州"
                );
    }

    @Test
    void persistsAndRestoresStructuredToolResults() {
        NanaConversationMapper mapper = mock(NanaConversationMapper.class);
        NanaConversationService service = service(mapper);
        NanaToolResult result = NanaToolResult.success(
                "job_search",
                "找到 1 个符合条件的在招职位",
                java.util.Map.of("total", 1),
                "trace-node-1"
        );
        NanaToolSuggestion suggestion = NanaToolSuggestion.prompt(
                "diagnose-resume",
                "诊断我的简历",
                "读取默认简历",
                "请诊断我的默认简历"
        );

        service.completeAssistant(
                "conversation-1",
                "message-1",
                "为你找到一个职位。",
                "",
                "COMPLETE",
                List.of(result),
                List.of(suggestion)
        );

        ArgumentCaptor<String> extensions =
                ArgumentCaptor.forClass(String.class);
        verify(mapper).completeAssistant(
                eq("message-1"),
                eq("conversation-1"),
                eq("为你找到一个职位。"),
                eq(""),
                extensions.capture(),
                eq("COMPLETE"),
                any()
        );
        assertThat(extensions.getValue())
                .contains("\"toolName\":\"job_search\"")
                .contains("\"total\":1")
                .contains("\"id\":\"diagnose-resume\"");

        when(mapper.findConversation(
                eq("conversation-1"),
                eq(PrincipalType.USER),
                eq(991L)
        )).thenReturn(new NanaConversationViews.Conversation(
                "conversation-1",
                "Java 职位",
                null,
                java.time.Instant.EPOCH,
                java.time.Instant.EPOCH,
                java.time.Instant.EPOCH
        ));
        when(mapper.findMessages("conversation-1", 20))
                .thenReturn(List.of(
                        new NanaConversationMapper.StoredMessage(
                                "message-1",
                                "assistant",
                                "为你找到一个职位。",
                                "",
                                "COMPLETE",
                                "trace-1",
                                extensions.getValue(),
                                java.time.Instant.EPOCH,
                                java.time.Instant.EPOCH
                        )
                ));

        var messages = service.messages(
                principal(),
                "conversation-1",
                20
        );

        assertThat(messages.items())
                .singleElement()
                .satisfies(message -> assertThat(message.toolResults())
                        .singleElement()
                        .satisfies(tool -> {
                            assertThat(tool.toolName())
                                    .isEqualTo("job_search");
                            assertThat(tool.status())
                                    .isEqualTo("SUCCESS");
                        }))
                .satisfies(message -> assertThat(message.suggestions())
                        .singleElement()
                        .satisfies(item -> assertThat(item.id())
                                .isEqualTo("diagnose-resume")));
    }

    private NanaConversationService service(
            NanaConversationMapper mapper
    ) {
        return new NanaConversationService(mapper, new ObjectMapper());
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
