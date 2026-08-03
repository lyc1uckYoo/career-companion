package com.careercompanion.recruitment.chat.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.chat.persistence.ChatMapper;
import com.careercompanion.recruitment.chat.web.ChatRequests;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    private static final AuthenticatedPrincipal APPLICANT =
            new AuthenticatedPrincipal(101, PrincipalType.USER, "applicant", List.of("USER"));

    @Test
    void persistsTrimmedMessageAndReturnsStoredFact() {
        ChatMapper mapper = mock(ChatMapper.class);
        ChatService service = new ChatService(mapper);
        when(mapper.countRelationship(
                PrincipalType.USER, 101, PrincipalType.ENTERPRISE, 202
        )).thenReturn(1L);
        when(mapper.findByClientMessageId(
                PrincipalType.USER, 101, "client-001"
        )).thenReturn(null);
        when(mapper.insert(any())).thenAnswer(invocation -> {
            ChatMapper.MessageWrite row = invocation.getArgument(0);
            row.setId(301L);
            return 1;
        });
        ChatViews.Message stored = new ChatViews.Message(
                301,
                "client-001",
                PrincipalType.USER,
                101,
                PrincipalType.ENTERPRISE,
                202,
                "hello",
                null,
                Instant.now()
        );
        when(mapper.findById(301)).thenReturn(stored);

        assertThat(service.send(
                APPLICANT,
                new ChatRequests.Send(
                        "client-001",
                        PrincipalType.ENTERPRISE,
                        202,
                        "  hello  "
                )
        )).isEqualTo(stored);
        verify(mapper).insert(any(ChatMapper.MessageWrite.class));
    }

    @Test
    void rejectsSameTypeOrMissingRecruitmentRelationship() {
        ChatService service = new ChatService(mock(ChatMapper.class));

        assertThatThrownBy(() -> service.send(
                APPLICANT,
                new ChatRequests.Send(
                        "client-002",
                        PrincipalType.USER,
                        202,
                        "hello"
                )
        )).isInstanceOf(ChatException.class);
    }

    @Test
    void marksConversationReadAndSoftDeletesOwnedMessage() {
        ChatMapper mapper = mock(ChatMapper.class);
        ChatService service = new ChatService(mapper);
        when(mapper.countRelationship(
                PrincipalType.USER, 101, PrincipalType.ENTERPRISE, 202
        )).thenReturn(1L);
        when(mapper.deleteForSender(anyLong(), any(), anyLong(), any()))
                .thenReturn(1);

        service.read(APPLICANT, PrincipalType.ENTERPRISE, 202);
        service.delete(APPLICANT, 301);

        verify(mapper).markConversationRead(
                any(), anyLong(), any(), anyLong(), any()
        );
        verify(mapper).deleteForSender(anyLong(), any(), anyLong(), any());
    }
}
