package com.careercompanion.recruitment.enterprise.admin.persistence;

import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewQuery;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface AdminEnterpriseReviewMapper {

    String DETAIL_SELECT = """
            SELECT
                c.id AS company_id,
                c.name,
                c.logo_url,
                c.industry,
                c.city,
                c.address,
                c.website_url,
                c.recruitment_url,
                c.scale_code,
                c.description,
                c.review_status,
                c.profile_version,
                c.submitted_at,
                c.created_at,
                c.updated_at,
                ea.id AS account_id,
                ea.username,
                ea.status AS account_status
            FROM company c
            LEFT JOIN enterprise_account ea ON ea.company_id = c.id
            WHERE c.id = #{companyId}
            """;

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM company c
            JOIN enterprise_account ea ON ea.company_id = c.id
            <where>
                <if test="query.keyword != null">
                    AND (
                        c.name LIKE CONCAT('%', #{query.keyword}, '%')
                        OR ea.username LIKE CONCAT('%', #{query.keyword}, '%')
                    )
                </if>
                <if test="query.reviewStatus != null">
                    AND c.review_status = #{query.reviewStatus}
                </if>
                <if test="query.accountStatus != null">
                    AND ea.status = #{query.accountStatus}
                </if>
            </where>
            </script>
            """)
    long count(@Param("query") AdminEnterpriseReviewQuery query);

    @Select("""
            <script>
            SELECT
                c.id AS company_id,
                c.name AS company_name,
                c.logo_url,
                c.industry,
                c.city,
                c.review_status,
                c.profile_version,
                c.submitted_at,
                ea.id AS account_id,
                ea.username,
                ea.status AS account_status,
                c.updated_at
            FROM company c
            JOIN enterprise_account ea ON ea.company_id = c.id
            <where>
                <if test="query.keyword != null">
                    AND (
                        c.name LIKE CONCAT('%', #{query.keyword}, '%')
                        OR ea.username LIKE CONCAT('%', #{query.keyword}, '%')
                    )
                </if>
                <if test="query.reviewStatus != null">
                    AND c.review_status = #{query.reviewStatus}
                </if>
                <if test="query.accountStatus != null">
                    AND ea.status = #{query.accountStatus}
                </if>
            </where>
            ORDER BY COALESCE(c.submitted_at, c.updated_at) DESC, c.id DESC
            LIMIT #{query.size} OFFSET #{query.offset}
            </script>
            """)
    List<AdminEnterpriseReviewSummaryRow> findPage(
            @Param("query") AdminEnterpriseReviewQuery query
    );

    @Select(DETAIL_SELECT)
    AdminEnterpriseReviewDetailRow findByCompanyId(
            @Param("companyId") long companyId
    );

    @Select(DETAIL_SELECT + " FOR UPDATE")
    AdminEnterpriseReviewDetailRow findByCompanyIdForUpdate(
            @Param("companyId") long companyId
    );

    @Select("""
            SELECT
                id,
                decision,
                reason,
                submitted_profile_version,
                reviewer_principal_id,
                trace_id,
                reviewed_at
            FROM enterprise_review_record
            WHERE company_id = #{companyId}
            ORDER BY reviewed_at DESC, id DESC
            """)
    List<AdminEnterpriseReviewHistoryRow> findHistory(
            @Param("companyId") long companyId
    );

    @Update("""
            UPDATE company
            SET review_status = #{targetStatus},
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{companyId}
              AND review_status = 'PENDING_REVIEW'
              AND profile_version = #{profileVersion}
              AND submitted_at IS NOT NULL
            """)
    int updateCompanyDecision(
            @Param("companyId") long companyId,
            @Param("profileVersion") long profileVersion,
            @Param("targetStatus") CompanyReviewStatus targetStatus
    );

    @Update("""
            UPDATE enterprise_account
            SET status = #{targetStatus},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{accountId}
              AND company_id = #{companyId}
              AND status = #{expectedStatus}
            """)
    int updateAccountStatus(
            @Param("accountId") long accountId,
            @Param("companyId") long companyId,
            @Param("expectedStatus") EnterpriseAccountStatus expectedStatus,
            @Param("targetStatus") EnterpriseAccountStatus targetStatus
    );

    @Insert("""
            INSERT INTO enterprise_review_record
                (company_id, submitted_profile_version, before_status,
                 after_status, decision, reason, reviewer_principal_type,
                 reviewer_principal_id, trace_id, reviewed_at)
            VALUES
                (#{companyId}, #{profileVersion}, 'PENDING_REVIEW',
                 #{targetStatus}, #{decision}, #{reason}, 'ADMIN',
                 #{reviewerPrincipalId}, #{traceId}, CURRENT_TIMESTAMP(3))
            """)
    int insertReviewRecord(
            @Param("companyId") long companyId,
            @Param("profileVersion") long profileVersion,
            @Param("targetStatus") CompanyReviewStatus targetStatus,
            @Param("decision") EnterpriseReviewDecision decision,
            @Param("reason") String reason,
            @Param("reviewerPrincipalId") long reviewerPrincipalId,
            @Param("traceId") String traceId
    );
}
