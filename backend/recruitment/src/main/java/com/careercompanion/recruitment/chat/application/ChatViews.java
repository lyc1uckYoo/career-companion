package com.careercompanion.recruitment.chat.application;

import com.careercompanion.framework.auth.PrincipalType;

import java.time.Instant;
import java.util.List;

public final class ChatViews {

    private ChatViews() {
    }

    public record Contact(PrincipalType targetType, long targetId, String displayName) {
    }

    public record Message(
            long id,
            String clientMessageId,
            PrincipalType senderType,
            long senderId,
            PrincipalType receiverType,
            long receiverId,
            String content,
            Instant readAt,
            Instant createdAt
    ) {
    }

    public record Thread(
            PrincipalType targetType,
            long targetId,
            String displayName,
            String lastContent,
            Instant lastMessageAt,
            long unreadCount
    ) {
    }

    public record Page<T>(List<T> items, int page, int size, long total) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record UnreadCount(long count) {
    }
}
