package com.careercompanion.recruitment.application.persistence;

import com.careercompanion.recruitment.application.application.ApplicantApplicationQuery;
import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface ApplicantApplicationMapper {

    String ROOT_COLUMNS = """
            id,
            applicant_id,
            company_id,
            job_id,
            source_resume_id,
            source_resume_version,
            job_content_version,
            job_title_snapshot,
            company_name_snapshot,
            status,
            version,
            idempotency_key,
            submission_request_hash,
            submitted_at,
            updated_at,
            terminal_at
            """;

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND idempotency_key = #{idempotencyKey}
            """)
    RootRow findByIdempotency(
            @Param("applicantId") long applicantId,
            @Param("idempotencyKey") String idempotencyKey
    );

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND job_id = #{jobId}
            """)
    RootRow findByApplicantAndJob(
            @Param("applicantId") long applicantId,
            @Param("jobId") long jobId
    );

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND id = #{applicationId}
            """)
    RootRow findOwned(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT
            """ + ROOT_COLUMNS + """
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND id = #{applicationId}
            FOR UPDATE
            """)
    RootRow findOwnedForUpdate(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId
    );

    @Select({
            "<script>",
            "SELECT", ROOT_COLUMNS,
            "FROM job_application",
            "WHERE applicant_id = #{applicantId}",
            "<if test='query.status != null'>",
            "AND status = #{query.status}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR company_name_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "ORDER BY updated_at DESC, id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<RootRow> findPage(
            @Param("applicantId") long applicantId,
            @Param("query") ApplicantApplicationQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM job_application",
            "WHERE applicant_id = #{applicantId}",
            "<if test='query.status != null'>",
            "AND status = #{query.status}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR company_name_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "</script>"
    })
    long count(
            @Param("applicantId") long applicantId,
            @Param("query") ApplicantApplicationQuery query
    );

    @Select("""
            SELECT
                j.id AS job_id,
                j.company_id,
                j.content_version AS job_content_version,
                j.title AS job_title,
                c.name AS company_name
            FROM job_position j
            JOIN company c ON c.id = j.company_id
            JOIN enterprise_account ea ON ea.company_id = c.id
            WHERE j.id = #{jobId}
              AND j.lifecycle_status = 'PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at > #{now})
              AND j.approved_content_version = j.content_version
              AND c.review_status = 'APPROVED'
              AND ea.status = 'ACTIVE'
            FOR UPDATE
            """)
    JobRow findVisibleJobForUpdate(
            @Param("jobId") long jobId,
            @Param("now") Instant now
    );

    @Select("""
            SELECT
                id,
                applicant_id,
                title,
                description,
                status,
                template_code,
                name,
                phone,
                email,
                target_position,
                avatar_url,
                completeness,
                version
            FROM applicant_resume
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
            FOR UPDATE
            """)
    ResumeRow findOwnedResumeForUpdate(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId
    );

    @Select("""
            SELECT
                id,
                school_name,
                major_name,
                degree,
                start_month,
                end_month,
                is_current AS current,
                description,
                sort_order
            FROM resume_education
            WHERE resume_id = #{resumeId}
            ORDER BY sort_order ASC, id ASC
            """)
    List<EducationRow> findEducation(@Param("resumeId") long resumeId);

    @Select("""
            SELECT
                id,
                company_name,
                position,
                employment_type,
                start_month,
                end_month,
                is_current AS current,
                description,
                sort_order
            FROM resume_experience
            WHERE resume_id = #{resumeId}
            ORDER BY sort_order ASC, id ASC
            """)
    List<ExperienceRow> findExperiences(@Param("resumeId") long resumeId);

    @Select("""
            SELECT id, skill_name AS name, sort_order
            FROM resume_skill
            WHERE resume_id = #{resumeId}
            ORDER BY sort_order ASC, id ASC
            """)
    List<SkillRow> findSkills(@Param("resumeId") long resumeId);

    @Insert("""
            INSERT INTO job_application (
                applicant_id,
                company_id,
                job_id,
                source_resume_id,
                source_resume_version,
                job_content_version,
                job_title_snapshot,
                company_name_snapshot,
                status,
                version,
                idempotency_key,
                submission_request_hash,
                submitted_at,
                updated_at,
                terminal_at
            ) VALUES (
                #{applicantId},
                #{companyId},
                #{jobId},
                #{sourceResumeId},
                #{sourceResumeVersion},
                #{jobContentVersion},
                #{jobTitleSnapshot},
                #{companyNameSnapshot},
                'SUBMITTED',
                0,
                #{idempotencyKey},
                #{requestHash},
                #{occurredAt},
                #{occurredAt},
                NULL
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertApplication(ApplicationInsert row);

    @Insert("""
            INSERT INTO application_resume_snapshot (
                application_id,
                schema_version,
                resume_title,
                template_code,
                applicant_name,
                phone,
                email,
                target_position,
                avatar_url,
                completeness,
                snapshot_json,
                content_hash,
                created_at
            ) VALUES (
                #{applicationId},
                1,
                #{resumeTitle},
                #{templateCode},
                #{applicantName},
                #{phone},
                #{email},
                #{targetPosition},
                #{avatarUrl},
                #{completeness},
                CAST(#{snapshotJson} AS JSON),
                #{contentHash},
                #{createdAt}
            )
            """)
    int insertSnapshot(SnapshotWrite row);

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
              AND applicant_id = #{applicantId}
              AND status = #{beforeStatus}
              AND version = #{beforeVersion}
            """)
    int withdraw(WithdrawWrite row);

    record RootRow(
            long id,
            long applicantId,
            long companyId,
            long jobId,
            Long sourceResumeId,
            long sourceResumeVersion,
            int jobContentVersion,
            String jobTitleSnapshot,
            String companyNameSnapshot,
            ApplicationStatus status,
            long version,
            String idempotencyKey,
            String submissionRequestHash,
            Instant submittedAt,
            Instant updatedAt,
            Instant terminalAt
    ) {
    }

    record JobRow(
            long jobId,
            long companyId,
            int jobContentVersion,
            String jobTitle,
            String companyName
    ) {
    }

    record ResumeRow(
            long id,
            long applicantId,
            String title,
            String description,
            String status,
            String templateCode,
            String name,
            String phone,
            String email,
            String targetPosition,
            String avatarUrl,
            int completeness,
            long version
    ) {
    }

    record EducationRow(
            long id,
            String schoolName,
            String majorName,
            String degree,
            String startMonth,
            String endMonth,
            boolean current,
            String description,
            int sortOrder
    ) {
    }

    record ExperienceRow(
            long id,
            String companyName,
            String position,
            String employmentType,
            String startMonth,
            String endMonth,
            boolean current,
            String description,
            int sortOrder
    ) {
    }

    record SkillRow(long id, String name, int sortOrder) {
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

    final class ApplicationInsert {
        private Long id;
        private final long applicantId;
        private final long companyId;
        private final long jobId;
        private final long sourceResumeId;
        private final long sourceResumeVersion;
        private final int jobContentVersion;
        private final String jobTitleSnapshot;
        private final String companyNameSnapshot;
        private final String idempotencyKey;
        private final String requestHash;
        private final Instant occurredAt;

        public ApplicationInsert(
                long applicantId,
                long companyId,
                long jobId,
                long sourceResumeId,
                long sourceResumeVersion,
                int jobContentVersion,
                String jobTitleSnapshot,
                String companyNameSnapshot,
                String idempotencyKey,
                String requestHash,
                Instant occurredAt
        ) {
            this.applicantId = applicantId;
            this.companyId = companyId;
            this.jobId = jobId;
            this.sourceResumeId = sourceResumeId;
            this.sourceResumeVersion = sourceResumeVersion;
            this.jobContentVersion = jobContentVersion;
            this.jobTitleSnapshot = jobTitleSnapshot;
            this.companyNameSnapshot = companyNameSnapshot;
            this.idempotencyKey = idempotencyKey;
            this.requestHash = requestHash;
            this.occurredAt = occurredAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public long getApplicantId() {
            return applicantId;
        }

        public long getCompanyId() {
            return companyId;
        }

        public long getJobId() {
            return jobId;
        }

        public long getSourceResumeId() {
            return sourceResumeId;
        }

        public long getSourceResumeVersion() {
            return sourceResumeVersion;
        }

        public int getJobContentVersion() {
            return jobContentVersion;
        }

        public String getJobTitleSnapshot() {
            return jobTitleSnapshot;
        }

        public String getCompanyNameSnapshot() {
            return companyNameSnapshot;
        }

        public String getIdempotencyKey() {
            return idempotencyKey;
        }

        public String getRequestHash() {
            return requestHash;
        }

        public Instant getOccurredAt() {
            return occurredAt;
        }
    }

    record SnapshotWrite(
            long applicationId,
            String resumeTitle,
            String templateCode,
            String applicantName,
            String phone,
            String email,
            String targetPosition,
            String avatarUrl,
            int completeness,
            String snapshotJson,
            String contentHash,
            Instant createdAt
    ) {
    }

    record EventWrite(
            long applicationId,
            ApplicationAction action,
            ApplicationStatus beforeStatus,
            ApplicationStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            ApplicationActorType actorType,
            long principalId,
            String reason,
            Instant occurredAt,
            String traceId
    ) {
    }

    record WithdrawWrite(
            long applicationId,
            long applicantId,
            ApplicationStatus beforeStatus,
            long beforeVersion,
            ApplicationStatus afterStatus,
            long afterVersion,
            Instant occurredAt,
            Instant terminalAt
    ) {
    }
}
