package com.careercompanion.recruitment.portal.persistence;

import com.careercompanion.recruitment.portal.application.PublicPortalViews;
import org.apache.ibatis.annotations.*;

import java.time.Instant;
import java.util.List;

@Mapper
public interface ApplicantCollectionMapper {
    @Select("""
            SELECT EXISTS(SELECT 1 FROM job_position j JOIN company c ON c.id=j.company_id
              JOIN enterprise_account ea ON ea.company_id=c.id
              WHERE j.id=#{id} AND j.lifecycle_status='PUBLISHED'
                AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
                AND c.review_status='APPROVED' AND ea.status='ACTIVE')
            """)
    boolean visibleJob(long id);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM company c JOIN enterprise_account ea ON ea.company_id=c.id
              WHERE c.id=#{id} AND c.review_status='APPROVED' AND ea.status='ACTIVE')
            """)
    boolean visibleCompany(long id);

    @Insert("""
            INSERT INTO applicant_job_collection(applicant_id,job_id,active)
            VALUES(#{applicantId},#{targetId},TRUE)
            ON DUPLICATE KEY UPDATE active=TRUE,updated_at=CURRENT_TIMESTAMP(3)
            """)
    void collectJob(@Param("applicantId") long applicantId, @Param("targetId") long targetId);

    @Insert("""
            INSERT INTO applicant_company_follow(applicant_id,company_id,active)
            VALUES(#{applicantId},#{targetId},TRUE)
            ON DUPLICATE KEY UPDATE active=TRUE,updated_at=CURRENT_TIMESTAMP(3)
            """)
    void followCompany(@Param("applicantId") long applicantId, @Param("targetId") long targetId);

    @Update("UPDATE applicant_job_collection SET active=FALSE,updated_at=CURRENT_TIMESTAMP(3) WHERE applicant_id=#{applicantId} AND job_id=#{targetId}")
    int uncollectJob(@Param("applicantId") long applicantId, @Param("targetId") long targetId);

    @Update("UPDATE applicant_company_follow SET active=FALSE,updated_at=CURRENT_TIMESTAMP(3) WHERE applicant_id=#{applicantId} AND company_id=#{targetId}")
    int unfollowCompany(@Param("applicantId") long applicantId, @Param("targetId") long targetId);

    @Select("SELECT job_id target_id,active,updated_at FROM applicant_job_collection WHERE applicant_id=#{applicantId} AND job_id=#{targetId}")
    PublicPortalViews.RelationStatus jobStatus(@Param("applicantId") long applicantId,
                                                @Param("targetId") long targetId);

    @Select("SELECT company_id target_id,active,updated_at FROM applicant_company_follow WHERE applicant_id=#{applicantId} AND company_id=#{targetId}")
    PublicPortalViews.RelationStatus companyStatus(@Param("applicantId") long applicantId,
                                                    @Param("targetId") long targetId);

    @Select("""
            SELECT
              (SELECT COUNT(*) FROM applicant_job_collection
               WHERE applicant_id=#{applicantId} AND active=TRUE
                 AND created_at>=TIMESTAMPADD(DAY,-#{days},CURRENT_TIMESTAMP(3))
                 AND created_at<CURRENT_TIMESTAMP(3))
              +(SELECT COUNT(*) FROM applicant_company_follow
               WHERE applicant_id=#{applicantId} AND active=TRUE
                 AND created_at>=TIMESTAMPADD(DAY,-#{days},CURRENT_TIMESTAMP(3))
                 AND created_at<CURRENT_TIMESTAMP(3))
            """)
    int recentCount(@Param("applicantId") long applicantId, @Param("days") int days);

    record RelationRow(long targetId, Instant createdAt, boolean hasNewJob) {
    }

    @Select("""
            <script>
            SELECT r.job_id target_id,r.created_at,FALSE has_new_job
            FROM applicant_job_collection r
            JOIN job_position j ON j.id=r.job_id
            JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE r.applicant_id=#{applicantId} AND r.active=TRUE
              AND j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            <if test="city != null">AND j.city=#{city}</if>
            <if test="employmentType != null">AND j.employment_type=#{employmentType}</if>
            <if test="companyScale != null">AND c.scale_code=#{companyScale}</if>
            <choose>
              <when test="sort == 'SALARY'">
                ORDER BY (j.salary_max IS NULL) ASC,j.salary_max DESC,j.salary_min DESC,
                  r.created_at DESC,r.id DESC
              </when>
              <when test="sort == 'DEADLINE'">
                ORDER BY (j.expires_at IS NULL) ASC,j.expires_at ASC,
                  r.created_at DESC,r.id DESC
              </when>
              <otherwise>ORDER BY r.created_at DESC,r.id DESC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<RelationRow> collectedJobs(@Param("applicantId") long applicantId,
                                    @Param("city") String city,
                                    @Param("employmentType") String employmentType,
                                    @Param("companyScale") Integer companyScale,
                                    @Param("sort") String sort,
                                    @Param("size") int size, @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM applicant_job_collection r
            JOIN job_position j ON j.id=r.job_id
            JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE r.applicant_id=#{applicantId} AND r.active=TRUE
              AND j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            <if test="city != null">AND j.city=#{city}</if>
            <if test="employmentType != null">AND j.employment_type=#{employmentType}</if>
            <if test="companyScale != null">AND c.scale_code=#{companyScale}</if>
            </script>
            """)
    long collectedJobCount(@Param("applicantId") long applicantId,
                           @Param("city") String city,
                           @Param("employmentType") String employmentType,
                           @Param("companyScale") Integer companyScale);

    @Select("""
            <script>
            SELECT r.company_id target_id,r.created_at,
              EXISTS(SELECT 1 FROM job_position j WHERE j.company_id=r.company_id
                AND j.lifecycle_status='PUBLISHED'
                AND j.published_at>=UTC_TIMESTAMP(3)-INTERVAL 3 DAY
                AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))) has_new_job
            FROM applicant_company_follow r
            JOIN company c ON c.id=r.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE r.applicant_id=#{applicantId} AND r.active=TRUE
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            <if test="city != null">AND c.city=#{city}</if>
            <if test="companyScale != null">AND c.scale_code=#{companyScale}</if>
            <if test="employmentType != null">
              AND EXISTS(SELECT 1 FROM job_position filter_job
                WHERE filter_job.company_id=c.id
                  AND filter_job.employment_type=#{employmentType}
                  AND filter_job.lifecycle_status='PUBLISHED'
                  AND (filter_job.expires_at IS NULL
                    OR filter_job.expires_at>UTC_TIMESTAMP(3)))
            </if>
            ORDER BY r.created_at DESC,r.id DESC LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<RelationRow> followedCompanies(@Param("applicantId") long applicantId,
                                        @Param("city") String city,
                                        @Param("employmentType") String employmentType,
                                        @Param("companyScale") Integer companyScale,
                                        @Param("size") int size, @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM applicant_company_follow r
            JOIN company c ON c.id=r.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE r.applicant_id=#{applicantId} AND r.active=TRUE
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            <if test="city != null">AND c.city=#{city}</if>
            <if test="companyScale != null">AND c.scale_code=#{companyScale}</if>
            <if test="employmentType != null">
              AND EXISTS(SELECT 1 FROM job_position filter_job
                WHERE filter_job.company_id=c.id
                  AND filter_job.employment_type=#{employmentType}
                  AND filter_job.lifecycle_status='PUBLISHED'
                  AND (filter_job.expires_at IS NULL
                    OR filter_job.expires_at>UTC_TIMESTAMP(3)))
            </if>
            </script>
            """)
    long followedCompanyCount(@Param("applicantId") long applicantId,
                              @Param("city") String city,
                              @Param("employmentType") String employmentType,
                              @Param("companyScale") Integer companyScale);
}
