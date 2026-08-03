package com.careercompanion.recruitment.chat.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.chat.application.ChatViews;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface ChatMapper {

    @Select("""
            <script>
            <choose>
              <when test='type.name() == "USER"'>
                SELECT DISTINCT 'ENTERPRISE' target_type, ea.id target_id, c.name display_name
                FROM job_application a
                JOIN enterprise_account ea
                  ON ea.company_id = a.company_id AND ea.status = 'ACTIVE'
                JOIN company c ON c.id = a.company_id
                WHERE a.applicant_id = #{id}
              </when>
              <otherwise>
                SELECT DISTINCT 'USER' target_type, aa.id target_id, aa.nickname display_name
                FROM enterprise_account ea
                JOIN job_application a ON a.company_id = ea.company_id
                JOIN applicant_account aa
                  ON aa.id = a.applicant_id AND aa.status = 'ACTIVE'
                WHERE ea.id = #{id}
              </otherwise>
            </choose>
            ORDER BY display_name, target_id
            </script>
            """)
    List<ChatViews.Contact> findContacts(
            @Param("type") PrincipalType type,
            @Param("id") long id
    );

    @Select("""
            <script>
            <choose>
              <when test='type.name() == "USER"'>
                SELECT COUNT(*)
                FROM job_application a
                JOIN enterprise_account ea
                  ON ea.company_id = a.company_id AND ea.status = 'ACTIVE'
                WHERE a.applicant_id = #{id}
                  AND ea.id = #{targetId}
                  AND #{targetType} = 'ENTERPRISE'
              </when>
              <otherwise>
                SELECT COUNT(*)
                FROM enterprise_account ea
                JOIN job_application a ON a.company_id = ea.company_id
                JOIN applicant_account aa
                  ON aa.id = a.applicant_id AND aa.status = 'ACTIVE'
                WHERE ea.id = #{id}
                  AND aa.id = #{targetId}
                  AND #{targetType} = 'USER'
              </otherwise>
            </choose>
            </script>
            """)
    long countRelationship(
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("targetType") PrincipalType targetType,
            @Param("targetId") long targetId
    );

    @Insert("""
            INSERT INTO private_message (
                client_message_id, sender_type, sender_id,
                receiver_type, receiver_id, content, created_at
            ) VALUES (
                #{clientMessageId}, #{senderType}, #{senderId},
                #{receiverType}, #{receiverId}, #{content}, #{createdAt}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(MessageWrite row);

    @Select("""
            SELECT id, client_message_id, sender_type, sender_id,
                   receiver_type, receiver_id, content, read_at, created_at
            FROM private_message
            WHERE sender_type = #{senderType}
              AND sender_id = #{senderId}
              AND client_message_id = #{clientMessageId}
            """)
    ChatViews.Message findByClientMessageId(
            @Param("senderType") PrincipalType senderType,
            @Param("senderId") long senderId,
            @Param("clientMessageId") String clientMessageId
    );

    @Select("""
            SELECT id, client_message_id, sender_type, sender_id,
                   receiver_type, receiver_id, content, read_at, created_at
            FROM private_message
            WHERE id = #{id}
            """)
    ChatViews.Message findById(@Param("id") long id);

    @Select("""
            SELECT id, client_message_id, sender_type, sender_id,
                   receiver_type, receiver_id, content, read_at, created_at
            FROM private_message
            WHERE (
                    sender_type = #{type} AND sender_id = #{id}
                AND receiver_type = #{targetType} AND receiver_id = #{targetId}
                AND sender_deleted_at IS NULL
            ) OR (
                    receiver_type = #{type} AND receiver_id = #{id}
                AND sender_type = #{targetType} AND sender_id = #{targetId}
                AND receiver_deleted_at IS NULL
            )
            ORDER BY created_at DESC, id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<ChatViews.Message> findMessages(
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("targetType") PrincipalType targetType,
            @Param("targetId") long targetId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*)
            FROM private_message
            WHERE (
                    sender_type = #{type} AND sender_id = #{id}
                AND receiver_type = #{targetType} AND receiver_id = #{targetId}
                AND sender_deleted_at IS NULL
            ) OR (
                    receiver_type = #{type} AND receiver_id = #{id}
                AND sender_type = #{targetType} AND sender_id = #{targetId}
                AND receiver_deleted_at IS NULL
            )
            """)
    long countMessages(
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("targetType") PrincipalType targetType,
            @Param("targetId") long targetId
    );

    @Select("""
            WITH visible AS (
                SELECT
                    CASE WHEN sender_type = #{type} AND sender_id = #{id}
                         THEN receiver_type ELSE sender_type END target_type,
                    CASE WHEN sender_type = #{type} AND sender_id = #{id}
                         THEN receiver_id ELSE sender_id END target_id,
                    id, content, created_at,
                    CASE WHEN receiver_type = #{type} AND receiver_id = #{id}
                                   AND read_at IS NULL
                         THEN 1 ELSE 0 END unread
                FROM private_message
                WHERE (sender_type = #{type} AND sender_id = #{id}
                       AND sender_deleted_at IS NULL)
                   OR (receiver_type = #{type} AND receiver_id = #{id}
                       AND receiver_deleted_at IS NULL)
            ),
            grouped AS (
                SELECT target_type, target_id, MAX(id) last_id,
                       MAX(created_at) last_message_at, SUM(unread) unread_count
                FROM visible
                GROUP BY target_type, target_id
            )
            SELECT g.target_type, g.target_id,
                   CASE WHEN g.target_type = 'USER'
                        THEN (SELECT nickname FROM applicant_account WHERE id = g.target_id)
                        ELSE (SELECT c.name FROM enterprise_account ea
                              JOIN company c ON c.id = ea.company_id
                              WHERE ea.id = g.target_id)
                   END display_name,
                   v.content last_content, g.last_message_at, g.unread_count
            FROM grouped g
            JOIN visible v ON v.id = g.last_id
            ORDER BY g.last_message_at DESC, g.last_id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<ChatViews.Thread> findThreads(
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(DISTINCT CONCAT(
                CASE WHEN sender_type = #{type} AND sender_id = #{id}
                     THEN receiver_type ELSE sender_type END,
                ':',
                CASE WHEN sender_type = #{type} AND sender_id = #{id}
                     THEN receiver_id ELSE sender_id END
            ))
            FROM private_message
            WHERE (sender_type = #{type} AND sender_id = #{id}
                   AND sender_deleted_at IS NULL)
               OR (receiver_type = #{type} AND receiver_id = #{id}
                   AND receiver_deleted_at IS NULL)
            """)
    long countThreads(
            @Param("type") PrincipalType type,
            @Param("id") long id
    );

    @Select("""
            SELECT COUNT(*)
            FROM private_message
            WHERE receiver_type = #{type}
              AND receiver_id = #{id}
              AND read_at IS NULL
              AND receiver_deleted_at IS NULL
            """)
    long countUnread(
            @Param("type") PrincipalType type,
            @Param("id") long id
    );

    @Update("""
            UPDATE private_message
            SET read_at = COALESCE(read_at, #{readAt})
            WHERE receiver_type = #{type}
              AND receiver_id = #{id}
              AND sender_type = #{targetType}
              AND sender_id = #{targetId}
              AND read_at IS NULL
              AND receiver_deleted_at IS NULL
            """)
    int markConversationRead(
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("targetType") PrincipalType targetType,
            @Param("targetId") long targetId,
            @Param("readAt") Instant readAt
    );

    @Update("""
            UPDATE private_message
            SET sender_deleted_at = COALESCE(sender_deleted_at, #{deletedAt})
            WHERE id = #{messageId}
              AND sender_type = #{type}
              AND sender_id = #{id}
            """)
    int deleteForSender(
            @Param("messageId") long messageId,
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("deletedAt") Instant deletedAt
    );

    @Update("""
            UPDATE private_message
            SET receiver_deleted_at = COALESCE(receiver_deleted_at, #{deletedAt})
            WHERE id = #{messageId}
              AND receiver_type = #{type}
              AND receiver_id = #{id}
            """)
    int deleteForReceiver(
            @Param("messageId") long messageId,
            @Param("type") PrincipalType type,
            @Param("id") long id,
            @Param("deletedAt") Instant deletedAt
    );

    final class MessageWrite {
        private Long id;
        private final String clientMessageId;
        private final PrincipalType senderType;
        private final long senderId;
        private final PrincipalType receiverType;
        private final long receiverId;
        private final String content;
        private final Instant createdAt;

        public MessageWrite(
                String clientMessageId,
                PrincipalType senderType,
                long senderId,
                PrincipalType receiverType,
                long receiverId,
                String content,
                Instant createdAt
        ) {
            this.clientMessageId = clientMessageId;
            this.senderType = senderType;
            this.senderId = senderId;
            this.receiverType = receiverType;
            this.receiverId = receiverId;
            this.content = content;
            this.createdAt = createdAt;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getClientMessageId() { return clientMessageId; }
        public PrincipalType getSenderType() { return senderType; }
        public long getSenderId() { return senderId; }
        public PrincipalType getReceiverType() { return receiverType; }
        public long getReceiverId() { return receiverId; }
        public String getContent() { return content; }
        public Instant getCreatedAt() { return createdAt; }
    }
}
