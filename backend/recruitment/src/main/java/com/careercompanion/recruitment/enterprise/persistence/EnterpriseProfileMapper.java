package com.careercompanion.recruitment.enterprise.persistence;

import com.careercompanion.recruitment.enterprise.application.EnterpriseProfileCommand;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface EnterpriseProfileMapper {

    String PROFILE_SELECT = """
            SELECT
                ea.id AS enterprise_id,
                ea.company_id AS linked_company_id,
                ea.status AS account_status,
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
                latest_review.submitted_profile_version AS last_reviewed_profile_version,
                latest_review.reason AS last_review_reason,
                latest_review.reviewed_at AS last_reviewed_at,
                c.created_at,
                c.updated_at
            FROM enterprise_account ea
            LEFT JOIN company c ON c.id = ea.company_id
            LEFT JOIN enterprise_review_record latest_review
                ON latest_review.id = (
                    SELECT review_record.id
                    FROM enterprise_review_record review_record
                    WHERE review_record.company_id = c.id
                    ORDER BY review_record.reviewed_at DESC, review_record.id DESC
                    LIMIT 1
                )
            WHERE ea.id = #{enterpriseId}
            """;

    @Select(PROFILE_SELECT)
    EnterpriseProfileRow findByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    @Select(PROFILE_SELECT + " FOR UPDATE")
    EnterpriseProfileRow findByEnterpriseIdForUpdate(
            @Param("enterpriseId") long enterpriseId
    );

    @Update("""
            UPDATE company
            SET name = #{command.name},
                logo_url = #{command.logoUrl},
                industry = #{command.industry},
                city = #{command.city},
                address = #{command.address},
                website_url = #{command.websiteUrl},
                recruitment_url = #{command.recruitmentUrl},
                scale_code = #{command.scaleCode},
                description = #{command.description},
                review_status = #{targetStatus},
                submitted_at = NULL,
                profile_version = profile_version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{companyId}
              AND profile_version = #{expectedVersion}
              AND review_status = #{expectedStatus}
            """)
    int updateCompanyProfile(
            @Param("companyId") long companyId,
            @Param("expectedVersion") long expectedVersion,
            @Param("expectedStatus") CompanyReviewStatus expectedStatus,
            @Param("targetStatus") CompanyReviewStatus targetStatus,
            @Param("command") EnterpriseProfileCommand command
    );

    @Update("""
            UPDATE company
            SET review_status = 'PENDING_REVIEW',
                submitted_at = CURRENT_TIMESTAMP(3),
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{companyId}
              AND profile_version = #{expectedVersion}
              AND review_status = #{expectedStatus}
            """)
    int submitReview(
            @Param("companyId") long companyId,
            @Param("expectedVersion") long expectedVersion,
            @Param("expectedStatus") CompanyReviewStatus expectedStatus
    );

    @Update("""
            UPDATE enterprise_account
            SET status = #{targetStatus},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{enterpriseId}
              AND company_id = #{companyId}
              AND status = #{expectedStatus}
            """)
    int updateAccountStatus(
            @Param("enterpriseId") long enterpriseId,
            @Param("companyId") long companyId,
            @Param("expectedStatus") EnterpriseAccountStatus expectedStatus,
            @Param("targetStatus") EnterpriseAccountStatus targetStatus
    );
}
