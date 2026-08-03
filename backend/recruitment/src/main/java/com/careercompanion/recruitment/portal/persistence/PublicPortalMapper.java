package com.careercompanion.recruitment.portal.persistence;

import com.careercompanion.recruitment.portal.application.PublicPortalViews;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PublicPortalMapper {
    String VISIBLE_COMPANY = """
            c.review_status='APPROVED'
            AND EXISTS (
              SELECT 1 FROM enterprise_account ea
              WHERE ea.company_id=c.id AND ea.status='ACTIVE'
            )
            """;

    @Select("""
            <script>
            SELECT c.id,c.name,c.logo_url,c.industry,c.city,c.scale_code,c.description,
              (SELECT COUNT(*) FROM job_position j
               WHERE j.company_id=c.id AND j.lifecycle_status='PUBLISHED'
                 AND (j.expires_at IS NULL OR j.expires_at &gt; UTC_TIMESTAMP(3))) open_job_count,
              (SELECT COUNT(*) FROM applicant_company_follow f
               WHERE f.company_id=c.id AND f.active=TRUE) follow_count
            FROM company c WHERE c.review_status='APPROVED'
              AND EXISTS (SELECT 1 FROM enterprise_account ea
                WHERE ea.company_id=c.id AND ea.status='ACTIVE')
            <if test="keywords != null">
              AND (c.name LIKE CONCAT('%%',#{keywords},'%%')
                OR c.industry LIKE CONCAT('%%',#{keywords},'%%')
                OR c.description LIKE CONCAT('%%',#{keywords},'%%'))
            </if>
            <if test="industry != null">AND c.industry=#{industry}</if>
            <if test="city != null">AND c.city=#{city}</if>
            ORDER BY c.updated_at DESC,c.id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<PublicPortalViews.CompanySummary> companies(
            @Param("keywords") String keywords, @Param("industry") String industry,
            @Param("city") String city, @Param("size") int size, @Param("offset") int offset);

    @Select("""
            SELECT c.id,c.name,c.logo_url,c.industry,c.city,c.scale_code,c.description,
              (SELECT COUNT(*) FROM job_position j
               WHERE j.company_id=c.id AND j.lifecycle_status='PUBLISHED'
                 AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))) open_job_count,
              (SELECT COUNT(*) FROM applicant_company_follow f
               WHERE f.company_id=c.id AND f.active=TRUE) follow_count
            FROM company c WHERE c.review_status='APPROVED'
              AND EXISTS (SELECT 1 FROM enterprise_account ea
                WHERE ea.company_id=c.id AND ea.status='ACTIVE')
            ORDER BY open_job_count DESC,c.updated_at DESC,c.id DESC
            LIMIT #{limit}
            """)
    List<PublicPortalViews.CompanySummary> homeCompanies(int limit);

    @Select("""
            <script>SELECT COUNT(*) FROM company c WHERE c.review_status='APPROVED'
              AND EXISTS (SELECT 1 FROM enterprise_account ea
                WHERE ea.company_id=c.id AND ea.status='ACTIVE')
            <if test="keywords != null">
              AND (c.name LIKE CONCAT('%%',#{keywords},'%%')
                OR c.industry LIKE CONCAT('%%',#{keywords},'%%')
                OR c.description LIKE CONCAT('%%',#{keywords},'%%'))
            </if>
            <if test="industry != null">AND c.industry=#{industry}</if>
            <if test="city != null">AND c.city=#{city}</if>
            </script>
            """)
    long countCompanies(@Param("keywords") String keywords, @Param("industry") String industry,
                        @Param("city") String city);

    @Select("""
            SELECT c.id,c.name,c.logo_url,c.industry,c.city,c.scale_code,c.description,
              (SELECT COUNT(*) FROM job_position j WHERE j.company_id=c.id
               AND j.lifecycle_status='PUBLISHED'
               AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))) open_job_count,
              (SELECT COUNT(*) FROM applicant_company_follow f
               WHERE f.company_id=c.id AND f.active=TRUE) follow_count,
              c.address,c.website_url,c.recruitment_url
            FROM company c WHERE c.id=#{id} AND c.review_status='APPROVED'
              AND EXISTS (SELECT 1 FROM enterprise_account ea
                WHERE ea.company_id=c.id AND ea.status='ACTIVE')
            """)
    PublicPortalViews.CompanyDetail company(long id);

    @Select("""
            SELECT c.id,c.name,c.logo_url,c.industry,c.city,c.scale_code,c.description,
              (SELECT COUNT(*) FROM job_position j WHERE j.company_id=c.id
               AND j.lifecycle_status='PUBLISHED'
               AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))) open_job_count,
              (SELECT COUNT(*) FROM applicant_company_follow f
               WHERE f.company_id=c.id AND f.active=TRUE) follow_count
            FROM company c
            WHERE c.id != #{id} AND c.review_status='APPROVED'
              AND EXISTS (SELECT 1 FROM enterprise_account ea
                WHERE ea.company_id=c.id AND ea.status='ACTIVE')
              AND (
                c.industry=(SELECT origin.industry FROM company origin WHERE origin.id=#{id})
                OR c.city=(SELECT origin.city FROM company origin WHERE origin.id=#{id})
              )
            ORDER BY
              (c.industry=(SELECT origin.industry FROM company origin WHERE origin.id=#{id})) DESC,
              (c.city=(SELECT origin.city FROM company origin WHERE origin.id=#{id})) DESC,
              open_job_count DESC,c.id DESC LIMIT #{limit}
            """)
    List<PublicPortalViews.CompanySummary> similarCompanies(
            @Param("id") long id, @Param("limit") int limit);

    @Select("SELECT id,name,type,location FROM public_school ORDER BY sort_order,id")
    List<PublicPortalViews.School> schools();

    record MajorRow(int id, String name, String category) {
    }

    @Select("SELECT id,name,COALESCE(category,'其他') category FROM public_major ORDER BY sort_order,id")
    List<MajorRow> majors();

    @Select("SELECT content FROM school_blessing ORDER BY id")
    List<String> blessings();

    @Select("SELECT id,avatar,name,title,text FROM success_testimonial ORDER BY sort_order,id")
    List<PublicPortalViews.Testimonial> testimonials();

    @Select("""
            SELECT
              (SELECT COUNT(*) FROM job_position j JOIN company c ON c.id=j.company_id
               JOIN enterprise_account ea ON ea.company_id=c.id
               WHERE j.lifecycle_status='PUBLISHED'
                 AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
                 AND c.review_status='APPROVED' AND ea.status='ACTIVE') job_count,
              (SELECT COUNT(*) FROM company c JOIN enterprise_account ea ON ea.company_id=c.id
               WHERE c.review_status='APPROVED' AND ea.status='ACTIVE') company_count,
              (SELECT COUNT(*) FROM applicant_account) applicant_count,
              (SELECT COUNT(*) FROM success_testimonial) success_case_count
            """)
    PublicPortalViews.Stats stats();

    @Select("""
            SELECT j.major_requirement name,COUNT(*) count
            FROM job_position j JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
              AND j.major_requirement IS NOT NULL AND TRIM(j.major_requirement)<>''
            GROUP BY j.major_requirement ORDER BY count DESC,name LIMIT #{limit}
            """)
    List<PublicPortalViews.Count> categories(int limit);

    @Select("""
            SELECT t.display_value name,COUNT(*) count
            FROM job_position_tag t JOIN job_position j ON j.id=t.job_id
            JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            GROUP BY t.normalized_value,t.display_value
            ORDER BY count DESC,name LIMIT #{limit}
            """)
    List<PublicPortalViews.Count> hotTags(int limit);
}
