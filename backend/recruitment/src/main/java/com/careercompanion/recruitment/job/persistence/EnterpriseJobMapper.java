package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.job.application.EnterpriseJobQuery;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface EnterpriseJobMapper {

    String JOB_COLUMNS = """
            j.id AS job_id,
            j.company_id,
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
            (
                SELECT rejection.reason
                FROM job_event_record rejection
                WHERE rejection.job_id = j.id
                  AND rejection.event_type = 'REJECT'
                ORDER BY rejection.occurred_at DESC, rejection.id DESC
                LIMIT 1
            ) AS latest_rejection_reason,
            (
                SELECT rejection.occurred_at
                FROM job_event_record rejection
                WHERE rejection.job_id = j.id
                  AND rejection.event_type = 'REJECT'
                ORDER BY rejection.occurred_at DESC, rejection.id DESC
                LIMIT 1
            ) AS latest_rejection_at,
            j.created_at,
            j.updated_at
            """;

    String FILTERS = """
            <if test="query.keyword != null">
                AND j.title LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='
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

    @Select(CONTEXT_SELECT)
    EnterpriseJobContextRow findContext(
            @Param("enterpriseId") long enterpriseId
    );

    @Select(CONTEXT_SELECT + " FOR UPDATE")
    EnterpriseJobContextRow findContextForUpdate(
            @Param("enterpriseId") long enterpriseId
    );

    @Select({
            "<script>",
            "SELECT", JOB_COLUMNS,
            "FROM job_position j",
            "WHERE j.company_id = #{companyId}",
            "AND j.archived_at IS NULL",
            FILTERS,
            "ORDER BY j.updated_at DESC, j.id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<EnterpriseJobRow> listOwnedJobs(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseJobQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM job_position j",
            "WHERE j.company_id = #{companyId}",
            "AND j.archived_at IS NULL",
            FILTERS,
            "</script>"
    })
    long countOwnedJobs(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseJobQuery query
    );

    @Select("""
            SELECT
                COUNT(*) AS total,
                COALESCE(SUM(lifecycle_status = 'PUBLISHED'), 0) AS publishing,
                COALESCE(SUM(lifecycle_status = 'DRAFT'), 0) AS draft,
                COALESCE(SUM(lifecycle_status = 'OFFLINE'), 0) AS offline,
                COALESCE(SUM(lifecycle_status = 'PENDING_REVIEW'), 0)
                    AS pending_review,
                COALESCE(SUM(lifecycle_status = 'REJECTED'), 0) AS rejected
            FROM job_position
            WHERE company_id = #{companyId}
              AND archived_at IS NULL
            """)
    JobStatsRow stats(@Param("companyId") long companyId);

    @Select({
            "SELECT", JOB_COLUMNS,
            "FROM job_position j",
            "WHERE j.id = #{jobId}",
            "AND j.company_id = #{companyId}",
            "AND j.archived_at IS NULL"
    })
    EnterpriseJobRow findOwnedJob(
            @Param("companyId") long companyId,
            @Param("jobId") long jobId
    );

    record JobStatsRow(
            long total,
            long publishing,
            long draft,
            long offline,
            long pendingReview,
            long rejected
    ) {
    }

    @Select({
            "SELECT", JOB_COLUMNS,
            "FROM job_position j",
            "WHERE j.id = #{jobId}",
            "AND j.company_id = #{companyId}",
            "AND j.archived_at IS NULL",
            "FOR UPDATE"
    })
    EnterpriseJobRow findOwnedJobForUpdate(
            @Param("companyId") long companyId,
            @Param("jobId") long jobId
    );

    @Update("""
            UPDATE job_position
            SET archived_at=#{archivedAt},archived_by=#{enterpriseId},
              updated_at=#{archivedAt}
            WHERE id=#{jobId} AND company_id=#{companyId}
              AND lifecycle_status='DRAFT' AND version=#{expectedVersion}
              AND archived_at IS NULL
            """)
    int archiveDraft(@Param("companyId") long companyId,
                     @Param("jobId") long jobId,
                     @Param("expectedVersion") long expectedVersion,
                     @Param("enterpriseId") long enterpriseId,
                     @Param("archivedAt") java.time.Instant archivedAt);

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
                occurred_at
            FROM job_event_record
            WHERE job_id = #{jobId}
            ORDER BY occurred_at DESC, id DESC
            LIMIT 50
            """)
    List<EnterpriseJobEventRow> findRecentEvents(
            @Param("jobId") long jobId
    );

    @Insert("""
            INSERT INTO job_position (
                company_id,
                title,
                employment_type,
                city,
                address,
                salary_min,
                salary_max,
                salary_description,
                experience_level,
                education_level,
                major_requirement,
                description,
                requirements,
                responsibilities,
                urgent,
                lifecycle_status,
                version,
                content_version,
                submitted_content_version,
                approved_content_version,
                submitted_at,
                published_at,
                offline_at,
                expires_at
            ) VALUES (
                #{row.companyId},
                #{row.content.title},
                #{row.content.employmentType},
                #{row.content.city},
                #{row.content.address},
                #{row.content.salaryMin},
                #{row.content.salaryMax},
                #{row.content.salaryDescription},
                #{row.content.experienceLevel},
                #{row.content.educationLevel},
                #{row.content.majorRequirement},
                #{row.content.description},
                #{row.content.requirements},
                #{row.content.responsibilities},
                #{row.content.urgent},
                #{row.state.lifecycleStatus},
                #{row.state.version},
                #{row.state.contentVersion},
                #{row.state.submittedContentVersion},
                #{row.state.approvedContentVersion},
                NULL,
                NULL,
                NULL,
                #{row.expiresAt}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "row.id")
    int insertJob(@Param("row") EnterpriseJobInsertRow row);

    @Update("""
            UPDATE job_position
            SET title = #{row.content.title},
                employment_type = #{row.content.employmentType},
                city = #{row.content.city},
                address = #{row.content.address},
                salary_min = #{row.content.salaryMin},
                salary_max = #{row.content.salaryMax},
                salary_description = #{row.content.salaryDescription},
                experience_level = #{row.content.experienceLevel},
                education_level = #{row.content.educationLevel},
                major_requirement = #{row.content.majorRequirement},
                description = #{row.content.description},
                requirements = #{row.content.requirements},
                responsibilities = #{row.content.responsibilities},
                urgent = #{row.content.urgent},
                lifecycle_status = #{row.state.lifecycleStatus},
                version = #{row.state.version},
                content_version = #{row.state.contentVersion},
                submitted_content_version = #{row.state.submittedContentVersion},
                approved_content_version = #{row.state.approvedContentVersion},
                submitted_at = #{row.submittedAt},
                published_at = #{row.publishedAt},
                offline_at = #{row.offlineAt},
                expires_at = #{row.expiresAt},
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{row.jobId}
              AND company_id = #{row.companyId}
              AND version = #{row.expectedVersion}
              AND lifecycle_status = #{row.expectedStatus}
            """)
    int updateJob(@Param("row") EnterpriseJobWriteRow row);

    @Delete("""
            DELETE FROM job_position_tag
            WHERE job_id = #{jobId}
            """)
    int deleteTags(@Param("jobId") long jobId);

    @Insert({
            "<script>",
            "INSERT INTO job_position_tag (",
            "job_id, normalized_value, display_value, sort_order",
            ") VALUES",
            "<foreach collection='tags' item='tag' separator=','>",
            "(#{jobId}, #{tag.normalizedValue}, #{tag.displayValue}, #{tag.sortOrder})",
            "</foreach>",
            "</script>"
    })
    int insertTags(
            @Param("jobId") long jobId,
            @Param("tags") List<EnterpriseJobTagRow> tags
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
                #{row.jobId},
                #{row.eventType},
                #{row.beforeStatus},
                #{row.afterStatus},
                #{row.jobVersionBefore},
                #{row.jobVersionAfter},
                #{row.contentVersion},
                #{row.reason},
                #{row.operatorPrincipalType},
                #{row.operatorPrincipalId},
                #{row.traceId},
                #{row.occurredAt}
            )
            """)
    int insertEvent(@Param("row") EnterpriseJobEventWriteRow row);
}
