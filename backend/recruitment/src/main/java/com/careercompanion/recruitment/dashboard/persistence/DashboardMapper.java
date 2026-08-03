package com.careercompanion.recruitment.dashboard.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.List;

@Mapper
public interface DashboardMapper {

    @Select("""
            SELECT company_id
            FROM enterprise_account
            WHERE id = #{principalId}
              AND company_id IS NOT NULL
            """)
    Long findCompanyId(@Param("principalId") long principalId);

    @Select("""
            SELECT
                COALESCE(SUM(CASE
                    WHEN lifecycle_status = 'PUBLISHED'
                     AND (expires_at IS NULL OR expires_at > #{asOf})
                    THEN 1 ELSE 0 END), 0) AS active_jobs,
                COUNT(*) AS total_jobs
            FROM job_position
            WHERE company_id = #{companyId}
            """)
    JobCounts countJobs(
            @Param("companyId") long companyId,
            @Param("asOf") Instant asOf
    );

    @Select("""
            SELECT
                COUNT(*) AS total_applications,
                COALESCE(SUM(CASE WHEN status = 'SUBMITTED' THEN 1 ELSE 0 END), 0)
                    AS pending_applications,
                COALESCE(SUM(CASE WHEN status <> 'SUBMITTED' THEN 1 ELSE 0 END), 0)
                    AS processed_applications
            FROM job_application
            WHERE company_id = #{companyId}
            """)
    ApplicationCounts countApplications(@Param("companyId") long companyId);

    @Select("""
            SELECT
                COUNT(*) AS total_interviews,
                COALESCE(SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END), 0)
                    AS completed_interviews,
                COALESCE(SUM(CASE
                    WHEN scheduled_start_at >= #{monthStart}
                     AND scheduled_start_at < #{monthEnd}
                    THEN 1 ELSE 0 END), 0) AS monthly_interviews
            FROM interview_schedule
            WHERE company_id = #{companyId}
            """)
    InterviewCounts countInterviews(
            @Param("companyId") long companyId,
            @Param("monthStart") Instant monthStart,
            @Param("monthEnd") Instant monthEnd
    );

    @Select("""
            SELECT
                COUNT(DISTINCT CASE WHEN e.action = 'ENTER_INTERVIEW'
                    THEN e.application_id END) AS interviewed_applications,
                COUNT(DISTINCT CASE WHEN e.action = 'MAKE_OFFER'
                    THEN e.application_id END) AS offered_applications
            FROM application_event_record e
            JOIN job_application a ON a.id = e.application_id
            WHERE a.company_id = #{companyId}
              AND e.action IN ('ENTER_INTERVIEW', 'MAKE_OFFER')
            """)
    OfferCounts countOffers(@Param("companyId") long companyId);

    @Select("SELECT COUNT(*) FROM applicant_account")
    long countUsers();

    @Select("SELECT COUNT(*) FROM applicant_resume")
    long countResumes();

    @Select("SELECT COUNT(*) FROM job_position")
    long countAllJobs();

    @Select("SELECT COUNT(*) FROM company")
    long countEnterprises();

    @Select("""
            <script>
            SELECT
                <choose>
                    <when test="granularity == 'MONTH'">
                        DATE_FORMAT(CONVERT_TZ(created_at, '+00:00', '+08:00'), '%Y-%m')
                    </when>
                    <otherwise>
                        DATE_FORMAT(CONVERT_TZ(created_at, '+00:00', '+08:00'), '%Y-%m-%d')
                    </otherwise>
                </choose> AS period,
                COUNT(*) AS value
            FROM ${tableName}
            WHERE created_at &gt;= #{start}
              AND created_at &lt; #{end}
            GROUP BY period
            ORDER BY period ASC
            </script>
            """)
    List<PeriodCount> countCreatedByPeriod(
            @Param("tableName") String tableName,
            @Param("granularity") String granularity,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    record JobCounts(long activeJobs, long totalJobs) {
    }

    record ApplicationCounts(
            long totalApplications,
            long pendingApplications,
            long processedApplications
    ) {
    }

    record InterviewCounts(
            long totalInterviews,
            long completedInterviews,
            long monthlyInterviews
    ) {
    }

    record OfferCounts(long interviewedApplications, long offeredApplications) {
    }

    record PeriodCount(String period, long value) {
    }
}
