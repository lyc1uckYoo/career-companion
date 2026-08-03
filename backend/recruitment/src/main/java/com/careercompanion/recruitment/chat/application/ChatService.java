package com.careercompanion.recruitment.chat.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.chat.persistence.ChatMapper;
import com.careercompanion.recruitment.chat.web.ChatRequests;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Profile("identity")
public class ChatService {

    private static final int MAX_PAGE_SIZE = 100;
    private final ChatMapper mapper;

    public ChatService(ChatMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<ChatViews.Contact> contacts(AuthenticatedPrincipal principal) {
        requireChatPrincipal(principal);
        return List.copyOf(mapper.findContacts(
                principal.principalType(),
                principal.principalId()
        ));
    }

    @Transactional(readOnly = true)
    public ChatViews.Page<ChatViews.Thread> threads(
            AuthenticatedPrincipal principal,
            int page,
            int size
    ) {
        requirePage(page, size);
        requireChatPrincipal(principal);
        return new ChatViews.Page<>(
                mapper.findThreads(
                        principal.principalType(),
                        principal.principalId(),
                        size,
                        (page - 1) * size
                ),
                page,
                size,
                mapper.countThreads(
                        principal.principalType(),
                        principal.principalId()
                )
        );
    }

    @Transactional(readOnly = true)
    public ChatViews.Page<ChatViews.Message> messages(
            AuthenticatedPrincipal principal,
            PrincipalType targetType,
            long targetId,
            int page,
            int size
    ) {
        requirePage(page, size);
        requireRelationship(principal, targetType, targetId);
        return new ChatViews.Page<>(
                mapper.findMessages(
                        principal.principalType(),
                        principal.principalId(),
                        targetType,
                        targetId,
                        size,
                        (page - 1) * size
                ),
                page,
                size,
                mapper.countMessages(
                        principal.principalType(),
                        principal.principalId(),
                        targetType,
                        targetId
                )
        );
    }

    @Transactional
    public ChatViews.Message send(
            AuthenticatedPrincipal principal,
            ChatRequests.Send request
    ) {
        String clientMessageId = request.clientMessageId() == null
                ? ""
                : request.clientMessageId().trim();
        String content = request.content() == null ? "" : request.content().trim();
        if (clientMessageId.length() < 8
                || clientMessageId.length() > 64
                || content.isEmpty()
                || content.length() > 2000) {
            throw ChatException.validation();
        }
        requireRelationship(principal, request.receiverType(), request.receiverId());

        ChatViews.Message existing = mapper.findByClientMessageId(
                principal.principalType(),
                principal.principalId(),
                clientMessageId
        );
        if (existing != null) {
            if (existing.receiverType() != request.receiverType()
                    || existing.receiverId() != request.receiverId()
                    || !existing.content().equals(content)) {
                throw ChatException.validation();
            }
            return existing;
        }

        ChatMapper.MessageWrite row = new ChatMapper.MessageWrite(
                clientMessageId,
                principal.principalType(),
                principal.principalId(),
                request.receiverType(),
                request.receiverId(),
                content,
                Instant.now()
        );
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException ignored) {
            ChatViews.Message replay = mapper.findByClientMessageId(
                    principal.principalType(),
                    principal.principalId(),
                    clientMessageId
            );
            if (replay != null) {
                return replay;
            }
            throw ignored;
        }
        return mapper.findById(row.getId());
    }

    @Transactional
    public void read(
            AuthenticatedPrincipal principal,
            PrincipalType targetType,
            long targetId
    ) {
        requireRelationship(principal, targetType, targetId);
        mapper.markConversationRead(
                principal.principalType(),
                principal.principalId(),
                targetType,
                targetId,
                Instant.now()
        );
    }

    @Transactional
    public void delete(AuthenticatedPrincipal principal, long messageId) {
        requireChatPrincipal(principal);
        Instant now = Instant.now();
        int affected = mapper.deleteForSender(
                messageId,
                principal.principalType(),
                principal.principalId(),
                now
        );
        if (affected == 0) {
            affected = mapper.deleteForReceiver(
                    messageId,
                    principal.principalType(),
                    principal.principalId(),
                    now
            );
        }
        if (affected == 0) {
            throw ChatException.notFound();
        }
    }

    @Transactional(readOnly = true)
    public ChatViews.UnreadCount unread(AuthenticatedPrincipal principal) {
        requireChatPrincipal(principal);
        return new ChatViews.UnreadCount(mapper.countUnread(
                principal.principalType(),
                principal.principalId()
        ));
    }

    private void requireRelationship(
            AuthenticatedPrincipal principal,
            PrincipalType targetType,
            long targetId
    ) {
        requireChatPrincipal(principal);
        if (targetId <= 0
                || targetType == null
                || targetType == PrincipalType.ADMIN
                || targetType == principal.principalType()
                || mapper.countRelationship(
                        principal.principalType(),
                        principal.principalId(),
                        targetType,
                        targetId
                ) == 0) {
            throw ChatException.forbidden();
        }
    }

    private void requireChatPrincipal(AuthenticatedPrincipal principal) {
        if (principal == null || principal.principalType() == PrincipalType.ADMIN) {
            throw ChatException.forbidden();
        }
    }

    private void requirePage(int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw ChatException.validation();
        }
    }
}
