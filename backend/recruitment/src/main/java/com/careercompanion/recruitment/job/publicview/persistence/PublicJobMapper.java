package com.careercompanion.recruitment.job.publicview.persistence;

import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.List;

@Mapper
public interface PublicJobMapper {

    String COLUMNS = """
            j.id AS job_id,
            j.company_id,
            c.name AS company_name,
            c.logo_url AS company_logo_url,
            c.review_status AS company_review_status,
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
            j.expires_at
            """;

    String FROM_VISIBLE = """
            FROM job_position j
            JOIN company c ON c.id = j.company_id
            JOIN enterprise_account ea ON ea.company_id = c.id
            WHERE j.lifecycle_status = 'PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at > #{now})
              AND c.review_status = 'APPROVED'
              AND ea.status = 'ACTIVE'
            """;

    String FILTERS = """
            <if test="query.keywords != null">
                AND (
                    j.title LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR c.name LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR j.major_requirement LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR j.description LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR j.requirements LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR j.responsibilities LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    OR EXISTS (
                        SELECT 1
                        FROM job_position_tag keyword_tag
                        WHERE keyword_tag.job_id = j.id
                          AND keyword_tag.display_value
                              LIKE CONCAT('%', #{query.keywords}, '%') ESCAPE '='
                    )
                )
            </if>
            <if test="query.cities.size() > 0">
                AND j.city IN
                <foreach collection="query.cities" item="city"
                         open="(" separator="," close=")">
                    #{city}
                </foreach>
            </if>
            <foreach collection="query.skills" item="skill">
                AND EXISTS (
                    SELECT 1
                    FROM job_position_tag required_tag
                    WHERE required_tag.job_id = j.id
                      AND required_tag.normalized_value = #{skill}
                )
            </foreach>
            <if test="query.salaryMin != null">
                AND j.salary_min IS NOT NULL
                AND j.salary_max IS NOT NULL
                AND j.salary_max >= #{query.salaryMin}
            </if>
            <if test="query.salaryMax != null">
                AND j.salary_min IS NOT NULL
                AND j.salary_max IS NOT NULL
                AND j.salary_min &lt;= #{query.salaryMax}
            </if>
            <if test="query.education != null">
                AND j.education_level = #{query.education}
            </if>
            <if test="query.company != null">
                AND c.name LIKE CONCAT('%', #{query.company}, '%') ESCAPE '='
            </if>
            <if test="query.employmentTypes.size() > 0">
                AND j.employment_type IN
                <foreach collection="query.employmentTypes" item="type"
                         open="(" separator="," close=")">
                    #{type}
                </foreach>
            </if>
            <if test="query.experience != null">
                AND j.experience_level = #{query.experience}
            </if>
            """;

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            FROM_VISIBLE,
            FILTERS,
            "</script>"
    })
    long count(
            @Param("query") PublicJobQuery query,
            @Param("now") Instant now
    );

    @Select({
            "<script>",
            "SELECT", COLUMNS,
            FROM_VISIBLE,
            FILTERS,
            "<choose>",
            "<when test=\"query.salarySort()\">",
            "ORDER BY (j.salary_max IS NULL) ASC, j.salary_max DESC,",
            "j.salary_min DESC, j.published_at DESC, j.id DESC",
            "</when>",
            "<when test=\"query.hotSort()\">",
            "ORDER BY j.urgent DESC, j.published_at DESC, j.id DESC",
            "</when>",
            "<otherwise>",
            "ORDER BY j.published_at DESC, j.id DESC",
            "</otherwise>",
            "</choose>",
            "LIMIT #{query.size} OFFSET #{query.offset}",
            "</script>"
    })
    List<PublicJobRow> findPage(
            @Param("query") PublicJobQuery query,
            @Param("now") Instant now
    );

    @Select({
            "SELECT", COLUMNS,
            FROM_VISIBLE,
            "AND j.id = #{jobId}"
    })
    PublicJobRow findVisibleById(
            @Param("jobId") long jobId,
            @Param("now") Instant now
    );

    @Select({
            "<script>",
            "SELECT job_id, normalized_value, display_value, sort_order",
            "FROM job_position_tag",
            "WHERE job_id IN",
            "<foreach collection='jobIds' item='jobId'",
            "open='(' separator=',' close=')'>",
            "#{jobId}",
            "</foreach>",
            "ORDER BY job_id ASC, sort_order ASC",
            "</script>"
    })
    List<PublicJobTagRow> findTagsByJobIds(
            @Param("jobIds") List<Long> jobIds
    );

    @Select({
            "SELECT", COLUMNS,
            FROM_VISIBLE,
            "AND j.id <> #{jobId}",
            "AND EXISTS (SELECT 1 FROM job_position origin WHERE origin.id=#{jobId}",
            "AND (j.company_id=origin.company_id OR j.employment_type=origin.employment_type",
            "OR j.city=origin.city OR EXISTS (SELECT 1 FROM job_position_tag jt",
            "JOIN job_position_tag ot ON ot.job_id=#{jobId}",
            "AND ot.normalized_value=jt.normalized_value WHERE jt.job_id=j.id)))",
            "ORDER BY (j.company_id=(SELECT company_id FROM job_position WHERE id=#{jobId})) DESC,",
            "(j.employment_type=(SELECT employment_type FROM job_position WHERE id=#{jobId})) DESC,",
            "(j.city=(SELECT city FROM job_position WHERE id=#{jobId})) DESC,",
            "(SELECT COUNT(*) FROM job_position_tag related_tag",
            "JOIN job_position_tag origin_tag ON origin_tag.job_id=#{jobId}",
            "AND origin_tag.normalized_value=related_tag.normalized_value",
            "WHERE related_tag.job_id=j.id) DESC,",
            "j.published_at DESC,j.id DESC LIMIT #{limit}"
    })
    List<PublicJobRow> findRelated(@Param("jobId") long jobId,
                                   @Param("limit") int limit,
                                   @Param("now") Instant now);

    @Select("""
            <script>
            SELECT j.id,j.title,j.company_id,c.name company_name
            FROM job_position j JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at&gt;#{now})
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            <if test="companyId != null">AND j.company_id=#{companyId}</if>
            <if test="keywords != null">
              AND (j.title LIKE CONCAT('%',#{keywords},'%')
                OR c.name LIKE CONCAT('%',#{keywords},'%'))
            </if>
            ORDER BY j.published_at DESC,j.id DESC LIMIT #{limit}
            </script>
            """)
    List<com.careercompanion.recruitment.job.publicview.application.PublicJobOptionView>
    findOptions(@Param("companyId") Long companyId,
                @Param("keywords") String keywords,
                @Param("limit") int limit,
                @Param("now") Instant now);
}
