package com.careercompanion.rag.nana.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.nana.application.NanaConversationViews;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface NanaConversationMapper {

    @Insert("""
            INSERT INTO nana_conversation (
                conversation_id, principal_type, principal_id, title,
                created_at, updated_at, last_message_at
            ) VALUES (
                #{conversationId}, #{principalType}, #{principalId}, #{title},
                #{createdAt}, #{createdAt}, #{createdAt}
            )
            """)
    int insertConversation(
            @Param("conversationId") String conversationId,
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId,
            @Param("title") String title,
            @Param("createdAt") Instant createdAt
    );

    @Select("""
            SELECT COUNT(*)
            FROM nana_conversation
            WHERE conversation_id = #{conversationId}
              AND principal_type = #{principalType}
              AND principal_id = #{principalId}
              AND status = 'ACTIVE'
            """)
    long countOwnedConversation(
            @Param("conversationId") String conversationId,
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId
    );

    @Update("""
            UPDATE nana_conversation
            SET title = #{title},
                updated_at = #{updatedAt}
            WHERE conversation_id = #{conversationId}
              AND principal_type = #{principalType}
              AND principal_id = #{principalId}
              AND status = 'ACTIVE'
            """)
    int updateConversationTitle(
            @Param("conversationId") String conversationId,
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId,
            @Param("title") String title,
            @Param("updatedAt") Instant updatedAt
    );

    @Select("""
            SELECT c.conversation_id, c.title,
                   (
                       SELECT LEFT(COALESCE(NULLIF(m.content, ''), '未完成的回答'), 100)
                       FROM nana_message m
                       WHERE m.conversation_id = c.conversation_id
                         AND m.status <> 'STREAMING'
                       ORDER BY m.sequence_id DESC
                       LIMIT 1
                   ) last_message_preview,
                   c.created_at, c.updated_at, c.last_message_at
            FROM nana_conversation c
            WHERE c.principal_type = #{principalType}
              AND c.principal_id = #{principalId}
              AND c.status = 'ACTIVE'
            ORDER BY c.last_message_at DESC, c.conversation_id DESC
            LIMIT #{limit}
            """)
    List<NanaConversationViews.Conversation> findConversations(
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId,
            @Param("limit") int limit
    );

    @Select("""
            SELECT conversation_id, title, NULL last_message_preview,
                   created_at, updated_at, last_message_at
            FROM nana_conversation
            WHERE conversation_id = #{conversationId}
              AND principal_type = #{principalType}
              AND principal_id = #{principalId}
              AND status = 'ACTIVE'
            """)
    NanaConversationViews.Conversation findConversation(
            @Param("conversationId") String conversationId,
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId
    );

    @Insert("""
            INSERT INTO nana_message (
                message_id, conversation_id, role, content, reasoning,
                status, trace_id, created_at, updated_at
            ) VALUES (
                #{messageId}, #{conversationId}, #{role}, #{content}, #{reasoning},
                #{status}, #{traceId}, #{createdAt}, #{createdAt}
            )
            """)
    int insertMessage(
            @Param("messageId") String messageId,
            @Param("conversationId") String conversationId,
            @Param("role") String role,
            @Param("content") String content,
            @Param("reasoning") String reasoning,
            @Param("status") String status,
            @Param("traceId") String traceId,
            @Param("createdAt") Instant createdAt
    );

    @Update("""
            UPDATE nana_message
            SET content = #{content},
                reasoning = #{reasoning},
                extensions_json = #{extensionsJson},
                status = #{status},
                updated_at = #{updatedAt}
            WHERE message_id = #{messageId}
              AND conversation_id = #{conversationId}
              AND role = 'assistant'
              AND status = 'STREAMING'
            """)
    int completeAssistant(
            @Param("messageId") String messageId,
            @Param("conversationId") String conversationId,
            @Param("content") String content,
            @Param("reasoning") String reasoning,
            @Param("extensionsJson") String extensionsJson,
            @Param("status") String status,
            @Param("updatedAt") Instant updatedAt
    );

    @Update("""
            UPDATE nana_conversation
            SET last_message_at = #{lastMessageAt},
                updated_at = #{lastMessageAt}
            WHERE conversation_id = #{conversationId}
            """)
    int touchConversation(
            @Param("conversationId") String conversationId,
            @Param("lastMessageAt") Instant lastMessageAt
    );

    @Select("""
            SELECT message_id, role, content, reasoning, status, trace_id,
                   extensions_json, created_at, updated_at
            FROM (
                SELECT sequence_id, message_id, role,
                       COALESCE(content, '') content,
                       COALESCE(reasoning, '') reasoning,
                       status, trace_id,
                       CAST(extensions_json AS CHAR) extensions_json,
                       created_at, updated_at
                FROM nana_message
                WHERE conversation_id = #{conversationId}
                ORDER BY sequence_id DESC
                LIMIT #{limit}
            ) recent
            ORDER BY sequence_id ASC
            """)
    List<StoredMessage> findMessages(
            @Param("conversationId") String conversationId,
            @Param("limit") int limit
    );

    @Select("""
            SELECT role, content
            FROM (
                SELECT sequence_id, role, content
                FROM nana_message
                WHERE conversation_id = #{conversationId}
                  AND status = 'COMPLETE'
                  AND content IS NOT NULL
                  AND CHAR_LENGTH(TRIM(content)) > 0
                ORDER BY sequence_id DESC
                LIMIT #{limit}
            ) recent
            ORDER BY sequence_id ASC
            """)
    List<ContextMessage> findRecentContext(
            @Param("conversationId") String conversationId,
            @Param("limit") int limit
    );

    @Delete("""
            DELETE FROM nana_conversation
            WHERE conversation_id = #{conversationId}
              AND principal_type = #{principalType}
              AND principal_id = #{principalId}
              AND status = 'ACTIVE'
            """)
    int deleteConversation(
            @Param("conversationId") String conversationId,
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId
    );

    record ContextMessage(String role, String content) {
    }

    record StoredMessage(
            String messageId,
            String role,
            String content,
            String reasoning,
            String status,
            String traceId,
            String extensionsJson,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
