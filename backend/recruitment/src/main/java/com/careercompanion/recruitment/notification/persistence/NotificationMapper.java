package com.careercompanion.recruitment.notification.persistence;

import com.careercompanion.recruitment.notification.application.NotificationQuery;
import com.careercompanion.recruitment.notification.domain.NotificationActionKind;
import com.careercompanion.recruitment.notification.domain.NotificationCategory;
import com.careercompanion.recruitment.notification.domain.NotificationRecipientType;
import com.careercompanion.recruitment.notification.domain.NotificationSourceType;
import com.careercompanion.recruitment.notification.domain.NotificationType;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface NotificationMapper {

    String VIEW_COLUMNS = """
            id,
            category,
            type,
            title,
            content,
            action_kind,
            action_resource_id,
            read_at,
            archived_at,
            withdrawn_at,
            created_at
            """;

    @Select("""
            SELECT id
            FROM enterprise_account
            WHERE company_id = #{companyId}
            """)
    Long findEnterpriseRecipient(@Param("companyId") long companyId);

    @Insert("""
            INSERT INTO notification (
                recipient_type,
                recipient_id,
                category,
                type,
                source_type,
                source_id,
                source_version,
                dedupe_key,
                title,
                content,
                action_kind,
                action_resource_id,
                created_at
            ) VALUES (
                #{recipientType},
                #{recipientId},
                #{category},
                #{type},
                #{sourceType},
                #{sourceId},
                #{sourceVersion},
                #{dedupeKey},
                #{title},
                #{content},
                #{actionKind},
                #{actionResourceId},
                #{createdAt}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(NotificationWrite row);

    @Select({
            "<script>",
            "SELECT", VIEW_COLUMNS,
            "FROM notification",
            "WHERE recipient_type = #{recipientType}",
            "AND recipient_id = #{recipientId}",
            "AND archived_at IS NULL",
            "AND withdrawn_at IS NULL",
            "<if test='query.readStatus != null'>",
            "<choose>",
            "<when test='query.readStatus.name() == \"READ\"'>",
            "AND read_at IS NOT NULL",
            "</when>",
            "<otherwise>",
            "AND read_at IS NULL",
            "</otherwise>",
            "</choose>",
            "</if>",
            "<if test='query.category != null'>",
            "AND category = #{query.category}",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND created_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND created_at &lt; #{query.dateTo}",
            "</if>",
            "ORDER BY created_at DESC, id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<NotificationRow> findPage(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("query") NotificationQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM notification",
            "WHERE recipient_type = #{recipientType}",
            "AND recipient_id = #{recipientId}",
            "AND archived_at IS NULL",
            "AND withdrawn_at IS NULL",
            "<if test='query.readStatus != null'>",
            "<choose>",
            "<when test='query.readStatus.name() == \"READ\"'>",
            "AND read_at IS NOT NULL",
            "</when>",
            "<otherwise>",
            "AND read_at IS NULL",
            "</otherwise>",
            "</choose>",
            "</if>",
            "<if test='query.category != null'>",
            "AND category = #{query.category}",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND created_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND created_at &lt; #{query.dateTo}",
            "</if>",
            "</script>"
    })
    long count(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("query") NotificationQuery query
    );

    @Select("""
            SELECT
            """ + VIEW_COLUMNS + """
            FROM notification
            WHERE id = #{notificationId}
              AND recipient_type = #{recipientType}
              AND recipient_id = #{recipientId}
              AND withdrawn_at IS NULL
            """)
    NotificationRow findAccessible(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("notificationId") long notificationId
    );

    @Select("""
            SELECT COUNT(*)
            FROM notification
            WHERE recipient_type = #{recipientType}
              AND recipient_id = #{recipientId}
              AND read_at IS NULL
              AND archived_at IS NULL
              AND withdrawn_at IS NULL
            """)
    long countUnread(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId
    );

    @Update("""
            UPDATE notification
            SET read_at = COALESCE(read_at, #{occurredAt})
            WHERE id = #{notificationId}
              AND recipient_type = #{recipientType}
              AND recipient_id = #{recipientId}
              AND withdrawn_at IS NULL
            """)
    int markRead(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("notificationId") long notificationId,
            @Param("occurredAt") Instant occurredAt
    );

    @Update("""
            UPDATE notification
            SET read_at = #{occurredAt}
            WHERE recipient_type = #{recipientType}
              AND recipient_id = #{recipientId}
              AND read_at IS NULL
              AND archived_at IS NULL
              AND withdrawn_at IS NULL
            """)
    int markAllRead(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("occurredAt") Instant occurredAt
    );

    @Update("""
            UPDATE notification
            SET archived_at = COALESCE(archived_at, #{occurredAt})
            WHERE id = #{notificationId}
              AND recipient_type = #{recipientType}
              AND recipient_id = #{recipientId}
              AND withdrawn_at IS NULL
            """)
    int archive(
            @Param("recipientType") NotificationRecipientType recipientType,
            @Param("recipientId") long recipientId,
            @Param("notificationId") long notificationId,
            @Param("occurredAt") Instant occurredAt
    );

    final class NotificationWrite {
        private Long id;
        private final NotificationRecipientType recipientType;
        private final long recipientId;
        private final NotificationCategory category;
        private final NotificationType type;
        private final NotificationSourceType sourceType;
        private final long sourceId;
        private final long sourceVersion;
        private final String dedupeKey;
        private final String title;
        private final String content;
        private final NotificationActionKind actionKind;
        private final Long actionResourceId;
        private final Instant createdAt;

        public NotificationWrite(
                NotificationRecipientType recipientType,
                long recipientId,
                NotificationCategory category,
                NotificationType type,
                NotificationSourceType sourceType,
                long sourceId,
                long sourceVersion,
                String dedupeKey,
                String title,
                String content,
                NotificationActionKind actionKind,
                Long actionResourceId,
                Instant createdAt
        ) {
            this.recipientType = recipientType;
            this.recipientId = recipientId;
            this.category = category;
            this.type = type;
            this.sourceType = sourceType;
            this.sourceId = sourceId;
            this.sourceVersion = sourceVersion;
            this.dedupeKey = dedupeKey;
            this.title = title;
            this.content = content;
            this.actionKind = actionKind;
            this.actionResourceId = actionResourceId;
            this.createdAt = createdAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public NotificationRecipientType getRecipientType() {
            return recipientType;
        }

        public long getRecipientId() {
            return recipientId;
        }

        public NotificationCategory getCategory() {
            return category;
        }

        public NotificationType getType() {
            return type;
        }

        public NotificationSourceType getSourceType() {
            return sourceType;
        }

        public long getSourceId() {
            return sourceId;
        }

        public long getSourceVersion() {
            return sourceVersion;
        }

        public String getDedupeKey() {
            return dedupeKey;
        }

        public String getTitle() {
            return title;
        }

        public String getContent() {
            return content;
        }

        public NotificationActionKind getActionKind() {
            return actionKind;
        }

        public Long getActionResourceId() {
            return actionResourceId;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }
    }

    record NotificationRow(
            long id,
            NotificationCategory category,
            NotificationType type,
            String title,
            String content,
            NotificationActionKind actionKind,
            Long actionResourceId,
            Instant readAt,
            Instant archivedAt,
            Instant withdrawnAt,
            Instant createdAt
    ) {
    }
}
