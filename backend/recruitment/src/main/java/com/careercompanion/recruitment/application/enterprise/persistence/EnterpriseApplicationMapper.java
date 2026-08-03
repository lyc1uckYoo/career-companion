package com.careercompanion.recruitment.application.enterprise.persistence;

import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.application.enterprise.application.EnterpriseApplicationQuery;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface EnterpriseApplicationMapper {

    String CONTEXT_SELECT = """
            SELECT
                ea.id AS enterprise_id,
                ea.company_id AS linked_company_id,
                ea.status AS account_status,
                c.id AS company_id,
                c.review_status AS company_review_status
            FROM enterprise_account ea
            LEFT JOIN company c ON c.id = ea.company_id
            WHERE ea.id = #{enterpriseId}
            """;

    String ROOT_COLUMNS = """
            a.id,
            a.applicant_id,
            a.company_id,
            a.job_id,
            a.job_title_snapshot,
            a.company_name_snapshot,
            a.status,
            a.version,
            a.submitted_at,
            a.updated_at,
            a.terminal_at
            """;

    @Select(CONTEXT_SELECT)
    ContextRow findContext(@Param("enterpriseId") long enterpriseId);

    @Select(CONTEXT_SELECT + " FOR UPDATE")
    ContextRow findContextForUpdate(@Param("enterpriseId") long enterpriseId);

    @Select({
            "<script>",
            "SELECT",
            "a.id, a.job_id, a.job_title_snapshot,",
            "a.company_id, a.company_name_snapshot,",
            "a.status, a.version,",
            "s.applicant_name, s.email, s.target_position, s.completeness,",
            "a.submitted_at, a.updated_at, a.terminal_at",
            "FROM job_application a",
            "JOIN application_resume_snapshot s ON s.application_id = a.id",
            "WHERE a.company_id = #{companyId}",
            "<if test='query.status != null'>",
            "AND a.status = #{query.status}",
            "</if>",
            "<if test='query.jobId != null'>",
            "AND a.job_id = #{query.jobId}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "s.applicant_name LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR s.email LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR a.job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "ORDER BY a.submitted_at DESC, a.id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<SummaryRow> findPage(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseApplicationQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM job_application a",
            "JOIN application_resume_snapshot s ON s.application_id = a.id",
            "WHERE a.company_id = #{companyId}",
            "<if test='query.status != null'>",
            "AND a.status = #{query.status}",
            "</if>",
            "<if test='query.jobId != null'>",
            "AND a.job_id = #{query.jobId}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "s.applicant_name LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR s.email LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR a.job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "</script>"
    })
    long count(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseApplicationQuery query
    );

    @Select("""
            SELECT
                COALESCE(SUM(status = 'SUBMITTED'), 0) AS pending_count,
                COALESCE(SUM(
                    submitted_at >= #{todayStart}
                    AND submitted_at < #{tomorrowStart}
                ), 0) AS today_new_count,
                COALESCE(SUM(status IN ('SCREENING', 'INTERVIEW')), 0)
                    AS interviewing_count,
                COALESCE(SUM(status = 'OFFER'), 0) AS offer_count
            FROM job_application
            WHERE company_id = #{companyId}
            """)
    ApplicationStatsRow stats(
            @Param("companyId") long companyId,
            @Param("todayStart") Instant todayStart,
            @Param("tomorrowStart") Instant tomorrowStart
    );

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application a
            WHERE a.company_id = #{companyId}
              AND a.id = #{applicationId}
            """)
    RootRow findOwned(
            @Param("companyId") long companyId,
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application a
            WHERE a.company_id = #{companyId}
              AND a.id = #{applicationId}
            FOR UPDATE
            """)
    RootRow findOwnedForUpdate(
            @Param("companyId") long companyId,
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT
                application_id,
                schema_version,
                CAST(snapshot_json AS CHAR) AS snapshot_json,
                content_hash,
                created_at
            FROM application_resume_snapshot
            WHERE application_id = #{applicationId}
            """)
    SnapshotRow findSnapshot(@Param("applicationId") long applicationId);

    @Select("""
            SELECT
                id,
                action,
                before_status,
                after_status,
                before_version,
                after_version,
                principal_type AS actor_type,
                reason,
                occurred_at
            FROM application_event_record
            WHERE application_id = #{applicationId}
            ORDER BY after_version ASC, id ASC
            """)
    List<EventRow> findTimeline(@Param("applicationId") long applicationId);

    @Update("""
            UPDATE job_application
            SET status = #{afterStatus},
                version = #{afterVersion},
                updated_at = #{occurredAt},
                terminal_at = #{terminalAt}
            WHERE id = #{applicationId}
              AND company_id = #{companyId}
              AND status = #{beforeStatus}
              AND version = #{beforeVersion}
            """)
    int transition(TransitionWrite row);

    @Insert("""
            INSERT INTO application_event_record (
                application_id,
                action,
                before_status,
                after_status,
                before_version,
                after_version,
                principal_type,
                principal_id,
                reason,
                occurred_at,
                trace_id
            ) VALUES (
                #{applicationId},
                #{action},
                #{beforeStatus},
                #{afterStatus},
                #{beforeVersion},
                #{afterVersion},
                #{actorType},
                #{principalId},
                #{reason},
                #{occurredAt},
                #{traceId}
            )
            """)
    int insertEvent(EventWrite row);

    @Select("""
            SELECT id
            FROM application_event_record
            WHERE application_id = #{applicationId}
              AND after_version = #{afterVersion}
            """)
    Long findEventId(
            @Param("applicationId") long applicationId,
            @Param("afterVersion") long afterVersion
    );

    record ContextRow(
            long enterpriseId,
            Long linkedCompanyId,
            EnterpriseAccountStatus accountStatus,
            Long companyId,
            CompanyReviewStatus companyReviewStatus
    ) {
    }

    record ApplicationStatsRow(
            long pendingCount,
            long todayNewCount,
            long interviewingCount,
            long offerCount
    ) {
    }

    record SummaryRow(
            long id,
            long jobId,
            String jobTitleSnapshot,
            long companyId,
            String companyNameSnapshot,
            ApplicationStatus status,
            long version,
            String applicantName,
            String email,
            String targetPosition,
            int completeness,
            Instant submittedAt,
            Instant updatedAt,
            Instant terminalAt
    ) {
    }

    record RootRow(
            long id,
            long applicantId,
            long companyId,
            long jobId,
            String jobTitleSnapshot,
            String companyNameSnapshot,
            ApplicationStatus status,
            long version,
            Instant submittedAt,
            Instant updatedAt,
            Instant terminalAt
    ) {
    }

    record SnapshotRow(
            long applicationId,
            int schemaVersion,
            String snapshotJson,
            String contentHash,
            Instant createdAt
    ) {
    }

    record EventRow(
            long id,
            ApplicationAction action,
            ApplicationStatus beforeStatus,
            ApplicationStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            ApplicationActorType actorType,
            String reason,
            Instant occurredAt
    ) {
    }

    record TransitionWrite(
            long applicationId,
            long companyId,
            ApplicationStatus beforeStatus,
            long beforeVersion,
            ApplicationStatus afterStatus,
            long afterVersion,
            Instant occurredAt,
            Instant terminalAt
    ) {
    }

    record EventWrite(
            long applicationId,
            ApplicationAction action,
            ApplicationStatus beforeStatus,
            ApplicationStatus afterStatus,
            long beforeVersion,
            long afterVersion,
            ApplicationActorType actorType,
            long principalId,
            String reason,
            Instant occurredAt,
            String traceId
    ) {
    }
}
