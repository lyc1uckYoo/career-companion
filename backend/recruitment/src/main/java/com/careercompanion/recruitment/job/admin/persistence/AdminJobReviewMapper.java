package com.careercompanion.recruitment.job.admin.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewQuery;
import com.careercompanion.recruitment.job.domain.JobEventType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobTagRow;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface AdminJobReviewMapper {

    String DETAIL_COLUMNS = """
            j.id AS job_id,
            j.company_id,
            c.name AS company_name,
            c.review_status AS company_review_status,
            ea.id AS enterprise_account_id,
            ea.username,
            ea.status AS account_status,
            j.title,
            j.employment_type,
            j.city,
            j.address,
            j.salary_min,
            j.salary_max,
            j.salary_description,
            j.experience_level,
            j.education_level,
            j.major_requirement,
            j.description,
            j.requirements,
            j.responsibilities,
            j.urgent,
            j.lifecycle_status,
            j.version,
            j.content_version,
            j.submitted_content_version,
            j.approved_content_version,
            j.submitted_at,
            j.published_at,
            j.offline_at,
            j.expires_at,
            j.created_at,
            j.updated_at
            """;

    String FILTERS = """
            <if test="query.keyword != null">
                AND (
                    j.title LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
                    OR c.name LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
                    OR ea.username LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
                )
            </if>
            <if test="query.status != null">
                AND j.lifecycle_status = #{query.status}
            </if>
            <if test="query.employmentType != null">
                AND j.employment_type = #{query.employmentType}
            </if>
            <if test="query.city != null">
                AND j.city = #{query.city}
            </if>
            """;

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM job_position j",
            "JOIN company c ON c.id = j.company_id",
            "JOIN enterprise_account ea ON ea.company_id = c.id",
            "WHERE 1 = 1",
            FILTERS,
            "</script>"
    })
    long count(@Param("query") AdminJobReviewQuery query);

    @Select({
            "<script>",
            "SELECT",
            "j.id AS job_id, j.title, j.company_id,",
            "c.name AS company_name,",
            "ea.id AS enterprise_account_id, ea.username,",
            "ea.status AS account_status,",
            "j.employment_type, j.city, j.urgent, j.lifecycle_status,",
            "j.version, j.content_version, j.submitted_content_version,",
            "j.submitted_at, j.published_at, j.expires_at, j.updated_at",
            "FROM job_position j",
            "JOIN company c ON c.id = j.company_id",
            "JOIN enterprise_account ea ON ea.company_id = c.id",
            "WHERE 1 = 1",
            FILTERS,
            "<choose>",
            "<when test=\"query.pendingReviewOrder()\">",
            "ORDER BY j.submitted_at ASC, j.id ASC",
            "</when>",
            "<otherwise>",
            "ORDER BY j.updated_at DESC, j.id DESC",
            "</otherwise>",
            "</choose>",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<AdminJobReviewSummaryRow> findPage(
            @Param("query") AdminJobReviewQuery query
    );

    @Select({
            "SELECT", DETAIL_COLUMNS,
            "FROM job_position j",
            "JOIN company c ON c.id = j.company_id",
            "LEFT JOIN enterprise_account ea ON ea.company_id = c.id",
            "WHERE j.id = #{jobId}"
    })
    AdminJobReviewRow findById(@Param("jobId") long jobId);

    @Select({
            "SELECT", DETAIL_COLUMNS,
            "FROM job_position j",
            "JOIN company c ON c.id = j.company_id",
            "LEFT JOIN enterprise_account ea ON ea.company_id = c.id",
            "WHERE j.id = #{jobId}",
            "FOR UPDATE"
    })
    AdminJobReviewRow findByIdForUpdate(@Param("jobId") long jobId);

    @Select("""
            SELECT normalized_value, display_value, sort_order
            FROM job_position_tag
            WHERE job_id = #{jobId}
            ORDER BY sort_order ASC
            """)
    List<EnterpriseJobTagRow> findTags(@Param("jobId") long jobId);

    @Select("""
            SELECT
                id AS event_id,
                event_type,
                before_status,
                after_status,
                job_version_before,
                job_version_after,
                content_version,
                reason,
                operator_principal_type,
                operator_principal_id,
                trace_id,
                occurred_at
            FROM job_event_record
            WHERE job_id = #{jobId}
            ORDER BY occurred_at DESC, id DESC
            LIMIT 50
            """)
    List<AdminJobReviewEventRow> findRecentEvents(
            @Param("jobId") long jobId
    );

    @Update("""
            UPDATE job_position j
            SET lifecycle_status = #{targetStatus},
                version = #{targetVersion},
                approved_content_version = #{approvedContentVersion},
                published_at = #{publishedAt},
                offline_at = #{offlineAt},
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE j.id = #{jobId}
              AND j.version = #{expectedVersion}
              AND j.submitted_content_version = #{submittedContentVersion}
              AND j.content_version = #{submittedContentVersion}
              AND j.lifecycle_status = 'PENDING_REVIEW'
              AND EXISTS (
                  SELECT 1
                  FROM company c
                  JOIN enterprise_account ea ON ea.company_id = c.id
                  WHERE c.id = j.company_id
                    AND c.review_status = 'APPROVED'
                    AND ea.status = 'ACTIVE'
              )
            """)
    int updateDecision(
            @Param("jobId") long jobId,
            @Param("expectedVersion") long expectedVersion,
            @Param("submittedContentVersion") long submittedContentVersion,
            @Param("targetStatus") JobLifecycleStatus targetStatus,
            @Param("targetVersion") long targetVersion,
            @Param("approvedContentVersion") Long approvedContentVersion,
            @Param("publishedAt") Instant publishedAt,
            @Param("offlineAt") Instant offlineAt
    );

    @Insert("""
            INSERT INTO job_event_record (
                job_id,
                event_type,
                before_status,
                after_status,
                job_version_before,
                job_version_after,
                content_version,
                reason,
                operator_principal_type,
                operator_principal_id,
                trace_id,
                occurred_at
            ) VALUES (
                #{jobId},
                #{eventType},
                #{beforeStatus},
                #{afterStatus},
                #{jobVersionBefore},
                #{jobVersionAfter},
                #{contentVersion},
                #{reason},
                #{operatorPrincipalType},
                #{operatorPrincipalId},
                #{traceId},
                #{occurredAt}
            )
            """)
    int insertEvent(
            @Param("jobId") long jobId,
            @Param("eventType") JobEventType eventType,
            @Param("beforeStatus") JobLifecycleStatus beforeStatus,
            @Param("afterStatus") JobLifecycleStatus afterStatus,
            @Param("jobVersionBefore") long jobVersionBefore,
            @Param("jobVersionAfter") long jobVersionAfter,
            @Param("contentVersion") long contentVersion,
            @Param("reason") String reason,
            @Param("operatorPrincipalType") PrincipalType operatorPrincipalType,
            @Param("operatorPrincipalId") long operatorPrincipalId,
            @Param("traceId") String traceId,
            @Param("occurredAt") Instant occurredAt
    );
}
