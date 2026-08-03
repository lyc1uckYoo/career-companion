package com.careercompanion.recruitment.notification.admin.persistence;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementQuery;
import com.careercompanion.recruitment.notification.domain.AnnouncementAction;
import com.careercompanion.recruitment.notification.domain.AnnouncementActorType;
import com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType;
import com.careercompanion.recruitment.notification.domain.AnnouncementStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface AdminAnnouncementMapper {

    String RECIPIENT_COUNT = """
            CASE
                WHEN a.status = 'DRAFT' THEN 0
                WHEN a.status = 'PUBLISHED' THEN (
                    SELECT COUNT(*)
                    FROM notification n
                    WHERE n.category = 'SYSTEM'
                      AND n.type = 'SYSTEM_ANNOUNCEMENT'
                      AND n.source_type = 'SYSTEM_ANNOUNCEMENT'
                      AND n.source_id = a.id
                      AND n.source_version = a.version
                )
                ELSE (
                    SELECT COUNT(*)
                    FROM notification n
                    WHERE n.category = 'SYSTEM'
                      AND n.type = 'SYSTEM_ANNOUNCEMENT'
                      AND n.source_type = 'SYSTEM_ANNOUNCEMENT'
                      AND n.source_id = a.id
                      AND n.source_version = (
                          SELECT ae.before_version
                          FROM system_announcement_event ae
                          WHERE ae.announcement_id = a.id
                            AND ae.action = 'WITHDRAW'
                          ORDER BY ae.after_version DESC, ae.id DESC
                          LIMIT 1
                      )
                )
            END
            """;

    String VIEW_COLUMNS = """
            a.id,
            a.title,
            a.content,
            a.audience_type,
            a.target_principal_id,
            a.status,
            a.version,
            a.created_by,
            """ + RECIPIENT_COUNT + """
            AS recipient_count,
            a.created_at,
            a.updated_at,
            a.published_at,
            a.withdrawn_at
            """;

    String FILTERS = """
            <if test="query.status != null">
                AND a.status = #{query.status}
            </if>
            <if test="query.audienceType != null">
                AND a.audience_type = #{query.audienceType}
            </if>
            <if test="query.keyword != null">
                AND (
                    a.title LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
                    OR a.content LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
                )
            </if>
            """;

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM system_announcement a",
            "WHERE a.deleted_at IS NULL",
            FILTERS,
            "</script>"
    })
    long count(@Param("query") AdminAnnouncementQuery query);

    @Select({
            "<script>",
            "SELECT", VIEW_COLUMNS,
            "FROM system_announcement a",
            "WHERE a.deleted_at IS NULL",
            FILTERS,
            "ORDER BY a.updated_at DESC, a.id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<AnnouncementRow> findPage(
            @Param("query") AdminAnnouncementQuery query
    );

    @Select({
            "SELECT", VIEW_COLUMNS,
            "FROM system_announcement a",
            "WHERE a.id = #{announcementId}",
            "AND a.deleted_at IS NULL"
    })
    AnnouncementRow findById(
            @Param("announcementId") long announcementId
    );

    @Select("""
            SELECT
                id,
                title,
                content,
                audience_type,
                target_principal_id,
                status,
                version,
                created_by,
                created_at,
                updated_at,
                published_at,
                withdrawn_at
            FROM system_announcement
            WHERE id = #{announcementId}
              AND deleted_at IS NULL
            FOR UPDATE
            """)
    AnnouncementStateRow findByIdForUpdate(
            @Param("announcementId") long announcementId
    );

    @Select("""
            SELECT
                id,
                action,
                before_status,
                after_status,
                before_version,
                after_version,
                content_hash,
                audience_type,
                target_principal_id,
                actor_type,
                actor_id,
                reason,
                occurred_at,
                trace_id
            FROM system_announcement_event
            WHERE announcement_id = #{announcementId}
            ORDER BY after_version ASC, id ASC
            """)
    List<AnnouncementEventRow> findEvents(
            @Param("announcementId") long announcementId
    );

    @Insert("""
            INSERT INTO system_announcement (
                title,
                content,
                audience_type,
                target_principal_id,
                status,
                version,
                created_by,
                created_at,
                updated_at,
                published_at,
                withdrawn_at
            ) VALUES (
                #{title},
                #{content},
                #{audienceType},
                #{targetPrincipalId},
                #{status},
                #{version},
                #{createdBy},
                #{createdAt},
                #{updatedAt},
                #{publishedAt},
                #{withdrawnAt}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAnnouncement(AnnouncementInsert row);

    @Update("""
            UPDATE system_announcement
            SET title = #{title},
                content = #{content},
                audience_type = #{audienceType},
                target_principal_id = #{targetPrincipalId},
                version = #{targetVersion},
                updated_at = #{updatedAt}
            WHERE id = #{announcementId}
              AND status = 'DRAFT'
              AND version = #{expectedVersion}
            """)
    int updateDraft(
            @Param("announcementId") long announcementId,
            @Param("expectedVersion") long expectedVersion,
            @Param("targetVersion") long targetVersion,
            @Param("title") String title,
            @Param("content") String content,
            @Param("audienceType") AnnouncementAudienceType audienceType,
            @Param("targetPrincipalId") Long targetPrincipalId,
            @Param("updatedAt") Instant updatedAt
    );

    @Update("""
            UPDATE system_announcement
            SET status = 'PUBLISHED',
                version = #{targetVersion},
                updated_at = #{publishedAt},
                published_at = #{publishedAt}
            WHERE id = #{announcementId}
              AND status = 'DRAFT'
              AND version = #{expectedVersion}
            """)
    int publish(
            @Param("announcementId") long announcementId,
            @Param("expectedVersion") long expectedVersion,
            @Param("targetVersion") long targetVersion,
            @Param("publishedAt") Instant publishedAt
    );

    @Update("""
            UPDATE system_announcement
            SET status = 'WITHDRAWN',
                version = #{targetVersion},
                updated_at = #{withdrawnAt},
                withdrawn_at = #{withdrawnAt}
            WHERE id = #{announcementId}
              AND status = 'PUBLISHED'
              AND version = #{expectedVersion}
            """)
    int withdraw(
            @Param("announcementId") long announcementId,
            @Param("expectedVersion") long expectedVersion,
            @Param("targetVersion") long targetVersion,
            @Param("withdrawnAt") Instant withdrawnAt
    );

    @Update("""
            UPDATE system_announcement
            SET deleted_at=#{deletedAt},deleted_by=#{actorId},
              updated_at=#{deletedAt}
            WHERE id=#{announcementId} AND status='DRAFT'
              AND version=#{expectedVersion} AND deleted_at IS NULL
            """)
    int deleteDraft(@Param("announcementId") long announcementId,
                    @Param("expectedVersion") long expectedVersion,
                    @Param("actorId") long actorId,
                    @Param("deletedAt") Instant deletedAt);

    @Insert("""
            INSERT INTO system_announcement_event (
                announcement_id,
                action,
                before_status,
                after_status,
                before_version,
                after_version,
                content_hash,
                audience_type,
                target_principal_id,
                actor_type,
                actor_id,
                reason,
                occurred_at,
                trace_id
            ) VALUES (
                #{announcementId},
                #{action},
                #{beforeStatus},
                #{afterStatus},
                #{beforeVersion},
                #{afterVersion},
                #{contentHash},
                #{audienceType},
                #{targetPrincipalId},
                #{actorType},
                #{actorId},
                #{reason},
                #{occurredAt},
                #{traceId}
            )
            """)
    int insertEvent(AnnouncementEventWrite row);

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
            )
            SELECT
                eligible.recipient_type,
                eligible.recipient_id,
                'SYSTEM',
                'SYSTEM_ANNOUNCEMENT',
                'SYSTEM_ANNOUNCEMENT',
                #{announcementId},
                #{sourceVersion},
                LOWER(SHA2(CONCAT(
                    eligible.recipient_type,
                    ':',
                    eligible.recipient_id,
                    ':SYSTEM_ANNOUNCEMENT:SYSTEM_ANNOUNCEMENT:',
                    #{announcementId},
                    ':',
                    #{sourceVersion}
                ), 256)),
                #{title},
                #{content},
                'NONE',
                NULL,
                #{createdAt}
            FROM (
                SELECT 'USER' AS recipient_type, aa.id AS recipient_id
                FROM applicant_account aa
                WHERE aa.status = 'ACTIVE'
                  AND (
                      #{audienceType} IN ('USER_ALL', 'ALL')
                      OR (
                          #{audienceType} = 'USER_ONE'
                          AND aa.id = #{targetPrincipalId}
                      )
                  )
                UNION ALL
                SELECT 'ENTERPRISE' AS recipient_type, ea.id AS recipient_id
                FROM enterprise_account ea
                WHERE ea.status IN ('ACTIVE', 'PENDING_REVIEW')
                  AND (
                      #{audienceType} IN ('ENTERPRISE_ALL', 'ALL')
                      OR (
                          #{audienceType} = 'ENTERPRISE_ONE'
                          AND ea.id = #{targetPrincipalId}
                      )
                  )
            ) eligible
            """)
    int fanout(
            @Param("announcementId") long announcementId,
            @Param("sourceVersion") long sourceVersion,
            @Param("audienceType") AnnouncementAudienceType audienceType,
            @Param("targetPrincipalId") Long targetPrincipalId,
            @Param("title") String title,
            @Param("content") String content,
            @Param("createdAt") Instant createdAt
    );

    @Update("""
            UPDATE notification
            SET withdrawn_at = #{withdrawnAt}
            WHERE category = 'SYSTEM'
              AND type = 'SYSTEM_ANNOUNCEMENT'
              AND source_type = 'SYSTEM_ANNOUNCEMENT'
              AND source_id = #{announcementId}
              AND source_version = #{publishVersion}
              AND withdrawn_at IS NULL
            """)
    int withdrawNotifications(
            @Param("announcementId") long announcementId,
            @Param("publishVersion") long publishVersion,
            @Param("withdrawnAt") Instant withdrawnAt
    );

    record AnnouncementRow(
            long id,
            String title,
            String content,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementStatus status,
            long version,
            long createdBy,
            long recipientCount,
            Instant createdAt,
            Instant updatedAt,
            Instant publishedAt,
            Instant withdrawnAt
    ) {
    }

    record AnnouncementStateRow(
            long id,
            String title,
            String content,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementStatus status,
            long version,
            long createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant publishedAt,
            Instant withdrawnAt
    ) {
    }

    record AnnouncementEventRow(
            long id,
            AnnouncementAction action,
            AnnouncementStatus beforeStatus,
            AnnouncementStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            String contentHash,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementActorType actorType,
            long actorId,
            String reason,
            Instant occurredAt,
            String traceId
    ) {
    }

    record AnnouncementEventWrite(
            long announcementId,
            AnnouncementAction action,
            AnnouncementStatus beforeStatus,
            AnnouncementStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            String contentHash,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementActorType actorType,
            long actorId,
            String reason,
            Instant occurredAt,
            String traceId
    ) {
    }

    final class AnnouncementInsert {
        private Long id;
        private final String title;
        private final String content;
        private final AnnouncementAudienceType audienceType;
        private final Long targetPrincipalId;
        private final AnnouncementStatus status;
        private final long version;
        private final long createdBy;
        private final Instant createdAt;
        private final Instant updatedAt;
        private final Instant publishedAt;
        private final Instant withdrawnAt;

        public AnnouncementInsert(
                String title,
                String content,
                AnnouncementAudienceType audienceType,
                Long targetPrincipalId,
                AnnouncementStatus status,
                long version,
                long createdBy,
                Instant createdAt,
                Instant updatedAt,
                Instant publishedAt,
                Instant withdrawnAt
        ) {
            this.title = title;
            this.content = content;
            this.audienceType = audienceType;
            this.targetPrincipalId = targetPrincipalId;
            this.status = status;
            this.version = version;
            this.createdBy = createdBy;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
            this.publishedAt = publishedAt;
            this.withdrawnAt = withdrawnAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getTitle() {
            return title;
        }

        public String getContent() {
            return content;
        }

        public AnnouncementAudienceType getAudienceType() {
            return audienceType;
        }

        public Long getTargetPrincipalId() {
            return targetPrincipalId;
        }

        public AnnouncementStatus getStatus() {
            return status;
        }

        public long getVersion() {
            return version;
        }

        public long getCreatedBy() {
            return createdBy;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }

        public Instant getPublishedAt() {
            return publishedAt;
        }

        public Instant getWithdrawnAt() {
            return withdrawnAt;
        }
    }
}
