package com.careercompanion.recruitment.interview.persistence;

import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.interview.application.ApplicantInterviewQuery;
import com.careercompanion.recruitment.interview.application.EnterpriseInterviewQuery;
import com.careercompanion.recruitment.interview.domain.InterviewAction;
import com.careercompanion.recruitment.interview.domain.InterviewActorType;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewResponse;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface InterviewMapper {

    String ROW_COLUMNS = """
            i.id,
            i.application_id,
            i.applicant_id,
            s.applicant_name,
            s.phone AS applicant_phone,
            s.email AS applicant_email,
            s.target_position,
            i.company_id,
            a.company_name_snapshot AS company_name,
            i.job_id,
            a.job_title_snapshot AS job_title,
            i.round_no,
            i.method,
            i.scheduled_start_at,
            i.duration_minutes,
            i.location_details,
            i.enterprise_note,
            i.status,
            i.applicant_response,
            i.version,
            i.terminal_at,
            i.created_at,
            i.updated_at
            """;

    String ROW_FROM = """
            FROM interview_schedule i
            JOIN job_application a ON a.id = i.application_id
            JOIN application_resume_snapshot s
              ON s.application_id = a.id
            """;

    @Select("""
            SELECT
                ea.id AS enterprise_id,
                ea.company_id,
                ea.status AS account_status,
                c.review_status AS company_review_status
            FROM enterprise_account ea
            JOIN company c ON c.id = ea.company_id
            WHERE ea.id = #{enterpriseId}
            """)
    EnterpriseContextRow findEnterpriseContext(
            @Param("enterpriseId") long enterpriseId
    );

    @Select("""
            SELECT
                ea.id AS enterprise_id,
                ea.company_id,
                ea.status AS account_status,
                c.review_status AS company_review_status
            FROM enterprise_account ea
            JOIN company c ON c.id = ea.company_id
            WHERE ea.id = #{enterpriseId}
            FOR UPDATE
            """)
    EnterpriseContextRow findEnterpriseContextForUpdate(
            @Param("enterpriseId") long enterpriseId
    );

    @Select("""
            SELECT
                a.id,
                a.applicant_id,
                a.company_id,
                a.job_id,
                a.job_title_snapshot,
                a.company_name_snapshot,
                a.status,
                a.version
            FROM job_application a
            WHERE a.id = #{applicationId}
              AND a.company_id = #{companyId}
            FOR UPDATE
            """)
    ApplicationRow findApplicationForSchedule(
            @Param("companyId") long companyId,
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT MAX(round_no)
            FROM interview_schedule
            WHERE application_id = #{applicationId}
            """)
    Integer findMaxRound(@Param("applicationId") long applicationId);

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.application_id = #{applicationId}
              AND i.status = 'SCHEDULED'
            """)
    InterviewRow findActiveByApplication(
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.application_id = #{applicationId}
              AND i.status = 'SCHEDULED'
            ORDER BY i.id ASC
            FOR UPDATE
            """)
    List<InterviewRow> findScheduledByApplicationForUpdate(
            @Param("applicationId") long applicationId
    );

    @Select({
            "<script>",
            "SELECT", ROW_COLUMNS, ROW_FROM,
            "WHERE i.applicant_id = #{applicantId}",
            "<if test='query.status != null'>",
            "AND i.status = #{query.status}",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND i.scheduled_start_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND i.scheduled_start_at &lt; #{query.dateTo}",
            "</if>",
            "ORDER BY i.scheduled_start_at DESC, i.id DESC",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<InterviewRow> findApplicantPage(
            @Param("applicantId") long applicantId,
            @Param("query") ApplicantInterviewQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)", ROW_FROM,
            "WHERE i.applicant_id = #{applicantId}",
            "<if test='query.status != null'>",
            "AND i.status = #{query.status}",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND i.scheduled_start_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND i.scheduled_start_at &lt; #{query.dateTo}",
            "</if>",
            "</script>"
    })
    long countApplicant(
            @Param("applicantId") long applicantId,
            @Param("query") ApplicantInterviewQuery query
    );

    @Select({
            "<script>",
            "SELECT", ROW_COLUMNS, ROW_FROM,
            "WHERE i.company_id = #{companyId}",
            "<if test='query.status != null'>",
            "AND i.status = #{query.status}",
            "</if>",
            "<if test='query.method != null'>",
            "AND i.method = #{query.method}",
            "</if>",
            "<if test='query.jobId != null'>",
            "AND i.job_id = #{query.jobId}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "s.applicant_name LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR s.email LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR a.job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND i.scheduled_start_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND i.scheduled_start_at &lt; #{query.dateTo}",
            "</if>",
            "<choose>",
            "<when test='query.sort.name() == \"TIME_DESC\"'>",
            "ORDER BY i.scheduled_start_at DESC, i.id DESC",
            "</when>",
            "<otherwise>",
            "ORDER BY i.scheduled_start_at ASC, i.id ASC",
            "</otherwise>",
            "</choose>",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<InterviewRow> findEnterprisePage(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseInterviewQuery query
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)", ROW_FROM,
            "WHERE i.company_id = #{companyId}",
            "<if test='query.status != null'>",
            "AND i.status = #{query.status}",
            "</if>",
            "<if test='query.method != null'>",
            "AND i.method = #{query.method}",
            "</if>",
            "<if test='query.jobId != null'>",
            "AND i.job_id = #{query.jobId}",
            "</if>",
            "<if test='query.keyword != null'>",
            "AND (",
            "s.applicant_name LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR s.email LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            "OR a.job_title_snapshot LIKE CONCAT('%', #{query.keyword}, '%') ESCAPE '='",
            ")",
            "</if>",
            "<if test='query.dateFrom != null'>",
            "AND i.scheduled_start_at &gt;= #{query.dateFrom}",
            "</if>",
            "<if test='query.dateTo != null'>",
            "AND i.scheduled_start_at &lt; #{query.dateTo}",
            "</if>",
            "</script>"
    })
    long countEnterprise(
            @Param("companyId") long companyId,
            @Param("query") EnterpriseInterviewQuery query
    );

    @Select("""
            SELECT
                COALESCE(SUM(
                    scheduled_start_at >= #{todayStart}
                    AND scheduled_start_at < #{tomorrowStart}
                ), 0) AS today_count,
                COALESCE(SUM(
                    scheduled_start_at >= #{todayStart}
                    AND scheduled_start_at < #{sevenDaysEnd}
                    AND status = 'SCHEDULED'
                ), 0) AS upcoming7_days_count,
                COALESCE(SUM(status = 'COMPLETED'), 0) AS finished_count,
                COALESCE(SUM(status = 'CANCELLED'), 0) AS cancelled_count
            FROM interview_schedule
            WHERE company_id = #{companyId}
            """)
    EnterpriseInterviewStatsRow enterpriseStats(
            @Param("companyId") long companyId,
            @Param("todayStart") Instant todayStart,
            @Param("tomorrowStart") Instant tomorrowStart,
            @Param("sevenDaysEnd") Instant sevenDaysEnd
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.id = #{interviewId}
              AND i.applicant_id = #{applicantId}
            """)
    InterviewRow findOwnedByApplicant(
            @Param("applicantId") long applicantId,
            @Param("interviewId") long interviewId
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.id = #{interviewId}
              AND i.applicant_id = #{applicantId}
            FOR UPDATE
            """)
    InterviewRow findOwnedByApplicantForUpdate(
            @Param("applicantId") long applicantId,
            @Param("interviewId") long interviewId
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.id = #{interviewId}
              AND i.company_id = #{companyId}
            """)
    InterviewRow findOwnedByCompany(
            @Param("companyId") long companyId,
            @Param("interviewId") long interviewId
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.id = #{interviewId}
              AND i.company_id = #{companyId}
            FOR UPDATE
            """)
    InterviewRow findOwnedByCompanyForUpdate(
            @Param("companyId") long companyId,
            @Param("interviewId") long interviewId
    );

    @Select("""
            SELECT
            """ + ROW_COLUMNS + ROW_FROM + """
            WHERE i.id = #{interviewId}
            """)
    InterviewRow findById(@Param("interviewId") long interviewId);

    @Insert("""
            INSERT INTO interview_schedule (
                application_id,
                applicant_id,
                company_id,
                job_id,
                round_no,
                method,
                scheduled_start_at,
                duration_minutes,
                location_details,
                enterprise_note,
                status,
                applicant_response,
                version,
                terminal_at,
                created_at,
                updated_at
            ) VALUES (
                #{applicationId},
                #{applicantId},
                #{companyId},
                #{jobId},
                #{roundNo},
                #{method},
                #{scheduledStartAt},
                #{durationMinutes},
                #{locationDetails},
                #{enterpriseNote},
                #{status},
                #{applicantResponse},
                #{version},
                #{terminalAt},
                #{createdAt},
                #{updatedAt}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertInterview(InterviewWrite row);

    @Update("""
            UPDATE interview_schedule
            SET method = #{method},
                scheduled_start_at = #{scheduledStartAt},
                duration_minutes = #{durationMinutes},
                location_details = #{locationDetails},
                enterprise_note = #{enterpriseNote},
                status = #{afterStatus},
                applicant_response = #{afterResponse},
                version = #{afterVersion},
                terminal_at = #{terminalAt},
                updated_at = #{occurredAt}
            WHERE id = #{interviewId}
              AND applicant_id = #{applicantId}
              AND company_id = #{companyId}
              AND status = #{beforeStatus}
              AND applicant_response = #{beforeResponse}
              AND version = #{beforeVersion}
            """)
    int transition(TransitionWrite row);

    @Insert("""
            INSERT INTO interview_event_record (
                interview_id,
                action,
                before_status,
                after_status,
                before_response,
                after_response,
                before_version,
                after_version,
                scheduled_start_at,
                duration_minutes,
                method,
                location_details,
                enterprise_note,
                actor_type,
                actor_id,
                reason,
                occurred_at,
                trace_id
            ) VALUES (
                #{interviewId},
                #{action},
                #{beforeStatus},
                #{afterStatus},
                #{beforeResponse},
                #{afterResponse},
                #{beforeVersion},
                #{afterVersion},
                #{scheduledStartAt},
                #{durationMinutes},
                #{method},
                #{locationDetails},
                #{enterpriseNote},
                #{actorType},
                #{actorId},
                #{reason},
                #{occurredAt},
                #{traceId}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertEvent(EventWrite row);

    @Select("""
            SELECT
                id,
                action,
                before_status,
                after_status,
                before_response,
                after_response,
                before_version,
                after_version,
                scheduled_start_at,
                duration_minutes,
                method,
                location_details,
                enterprise_note,
                actor_type,
                reason,
                occurred_at
            FROM interview_event_record
            WHERE interview_id = #{interviewId}
            ORDER BY after_version ASC, id ASC
            """)
    List<EventRow> findTimeline(@Param("interviewId") long interviewId);

    record EnterpriseContextRow(
            long enterpriseId,
            long companyId,
            EnterpriseAccountStatus accountStatus,
            CompanyReviewStatus companyReviewStatus
    ) {
    }

    record EnterpriseInterviewStatsRow(
            long todayCount,
            long upcoming7DaysCount,
            long finishedCount,
            long cancelledCount
    ) {
    }

    record ApplicationRow(
            long id,
            long applicantId,
            long companyId,
            long jobId,
            String jobTitleSnapshot,
            String companyNameSnapshot,
            ApplicationStatus status,
            long version
    ) {
    }

    record InterviewRow(
            long id,
            long applicationId,
            long applicantId,
            String applicantName,
            String applicantPhone,
            String applicantEmail,
            String targetPosition,
            long companyId,
            String companyName,
            long jobId,
            String jobTitle,
            int roundNo,
            InterviewMethod method,
            Instant scheduledStartAt,
            int durationMinutes,
            String locationDetails,
            String enterpriseNote,
            InterviewStatus status,
            InterviewResponse applicantResponse,
            long version,
            Instant terminalAt,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record EventRow(
            long id,
            InterviewAction action,
            InterviewStatus beforeStatus,
            InterviewStatus afterStatus,
            InterviewResponse beforeResponse,
            InterviewResponse afterResponse,
            Long beforeVersion,
            long afterVersion,
            Instant scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            String enterpriseNote,
            InterviewActorType actorType,
            String reason,
            Instant occurredAt
    ) {
    }

    final class InterviewWrite {
        private Long id;
        private final long applicationId;
        private final long applicantId;
        private final long companyId;
        private final long jobId;
        private final int roundNo;
        private final InterviewMethod method;
        private final Instant scheduledStartAt;
        private final int durationMinutes;
        private final String locationDetails;
        private final String enterpriseNote;
        private final InterviewStatus status;
        private final InterviewResponse applicantResponse;
        private final long version;
        private final Instant terminalAt;
        private final Instant createdAt;
        private final Instant updatedAt;

        public InterviewWrite(
                long applicationId,
                long applicantId,
                long companyId,
                long jobId,
                int roundNo,
                InterviewMethod method,
                Instant scheduledStartAt,
                int durationMinutes,
                String locationDetails,
                String enterpriseNote,
                InterviewStatus status,
                InterviewResponse applicantResponse,
                long version,
                Instant terminalAt,
                Instant createdAt,
                Instant updatedAt
        ) {
            this.applicationId = applicationId;
            this.applicantId = applicantId;
            this.companyId = companyId;
            this.jobId = jobId;
            this.roundNo = roundNo;
            this.method = method;
            this.scheduledStartAt = scheduledStartAt;
            this.durationMinutes = durationMinutes;
            this.locationDetails = locationDetails;
            this.enterpriseNote = enterpriseNote;
            this.status = status;
            this.applicantResponse = applicantResponse;
            this.version = version;
            this.terminalAt = terminalAt;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public long getApplicationId() {
            return applicationId;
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

        public int getRoundNo() {
            return roundNo;
        }

        public InterviewMethod getMethod() {
            return method;
        }

        public Instant getScheduledStartAt() {
            return scheduledStartAt;
        }

        public int getDurationMinutes() {
            return durationMinutes;
        }

        public String getLocationDetails() {
            return locationDetails;
        }

        public String getEnterpriseNote() {
            return enterpriseNote;
        }

        public InterviewStatus getStatus() {
            return status;
        }

        public InterviewResponse getApplicantResponse() {
            return applicantResponse;
        }

        public long getVersion() {
            return version;
        }

        public Instant getTerminalAt() {
            return terminalAt;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }
    }

    record TransitionWrite(
            long interviewId,
            long applicantId,
            long companyId,
            InterviewStatus beforeStatus,
            InterviewResponse beforeResponse,
            long beforeVersion,
            InterviewStatus afterStatus,
            InterviewResponse afterResponse,
            long afterVersion,
            InterviewMethod method,
            Instant scheduledStartAt,
            int durationMinutes,
            String locationDetails,
            String enterpriseNote,
            Instant terminalAt,
            Instant occurredAt
    ) {
    }

    final class EventWrite {
        private Long id;
        private final long interviewId;
        private final InterviewAction action;
        private final InterviewStatus beforeStatus;
        private final InterviewStatus afterStatus;
        private final InterviewResponse beforeResponse;
        private final InterviewResponse afterResponse;
        private final Long beforeVersion;
        private final long afterVersion;
        private final Instant scheduledStartAt;
        private final int durationMinutes;
        private final InterviewMethod method;
        private final String locationDetails;
        private final String enterpriseNote;
        private final InterviewActorType actorType;
        private final Long actorId;
        private final String reason;
        private final Instant occurredAt;
        private final String traceId;

        public EventWrite(
                long interviewId,
                InterviewAction action,
                InterviewStatus beforeStatus,
                InterviewStatus afterStatus,
                InterviewResponse beforeResponse,
                InterviewResponse afterResponse,
                Long beforeVersion,
                long afterVersion,
                Instant scheduledStartAt,
                int durationMinutes,
                InterviewMethod method,
                String locationDetails,
                String enterpriseNote,
                InterviewActorType actorType,
                Long actorId,
                String reason,
                Instant occurredAt,
                String traceId
        ) {
            this.interviewId = interviewId;
            this.action = action;
            this.beforeStatus = beforeStatus;
            this.afterStatus = afterStatus;
            this.beforeResponse = beforeResponse;
            this.afterResponse = afterResponse;
            this.beforeVersion = beforeVersion;
            this.afterVersion = afterVersion;
            this.scheduledStartAt = scheduledStartAt;
            this.durationMinutes = durationMinutes;
            this.method = method;
            this.locationDetails = locationDetails;
            this.enterpriseNote = enterpriseNote;
            this.actorType = actorType;
            this.actorId = actorId;
            this.reason = reason;
            this.occurredAt = occurredAt;
            this.traceId = traceId;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public long getInterviewId() {
            return interviewId;
        }

        public InterviewAction getAction() {
            return action;
        }

        public InterviewStatus getBeforeStatus() {
            return beforeStatus;
        }

        public InterviewStatus getAfterStatus() {
            return afterStatus;
        }

        public InterviewResponse getBeforeResponse() {
            return beforeResponse;
        }

        public InterviewResponse getAfterResponse() {
            return afterResponse;
        }

        public Long getBeforeVersion() {
            return beforeVersion;
        }

        public long getAfterVersion() {
            return afterVersion;
        }

        public Instant getScheduledStartAt() {
            return scheduledStartAt;
        }

        public int getDurationMinutes() {
            return durationMinutes;
        }

        public InterviewMethod getMethod() {
            return method;
        }

        public String getLocationDetails() {
            return locationDetails;
        }

        public String getEnterpriseNote() {
            return enterpriseNote;
        }

        public InterviewActorType getActorType() {
            return actorType;
        }

        public Long getActorId() {
            return actorId;
        }

        public String getReason() {
            return reason;
        }

        public Instant getOccurredAt() {
            return occurredAt;
        }

        public String getTraceId() {
            return traceId;
        }
    }
}
