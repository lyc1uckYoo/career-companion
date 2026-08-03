package com.careercompanion.recruitment.resume.persistence;

import com.careercompanion.recruitment.resume.application.ResumeContentCommand;
import com.careercompanion.recruitment.resume.application.ResumeEducationCommand;
import com.careercompanion.recruitment.resume.application.ResumeExperienceCommand;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ApplicantResumeMapper {

    String SUMMARY_COLUMNS = """
            SELECT
                id,
                applicant_id,
                title,
                description,
                status,
                is_default AS default_resume,
                template_code,
                name,
                phone,
                email,
                target_position,
                avatar_url,
                completeness,
                version,
                created_at,
                updated_at
            FROM applicant_resume
            """;

    @Select("""
            SELECT COUNT(*)
            FROM applicant_resume
            WHERE applicant_id = #{applicantId}
            """)
    long countByApplicantId(@Param("applicantId") long applicantId);

    @Select(SUMMARY_COLUMNS + """
            WHERE applicant_id = #{applicantId}
            ORDER BY is_default DESC, updated_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ResumeSummaryRow> findPage(
            @Param("applicantId") long applicantId,
            @Param("offset") long offset,
            @Param("limit") int limit
    );

    @Select(SUMMARY_COLUMNS + """
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
            """)
    ResumeSummaryRow findOwned(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId
    );

    @Select(SUMMARY_COLUMNS + """
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
            FOR UPDATE
            """)
    ResumeSummaryRow findOwnedForUpdate(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId
    );

    @Select(SUMMARY_COLUMNS + """
            WHERE applicant_id = #{applicantId}
            ORDER BY id
            FOR UPDATE
            """)
    List<ResumeSummaryRow> findAllOwnedForUpdate(
            @Param("applicantId") long applicantId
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
            ORDER BY sort_order, id
            """)
    List<ResumeEducationRow> findEducation(@Param("resumeId") long resumeId);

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
            ORDER BY sort_order, id
            """)
    List<ResumeExperienceRow> findExperience(@Param("resumeId") long resumeId);

    @Select("""
            SELECT
                id,
                skill_name AS name,
                sort_order
            FROM resume_skill
            WHERE resume_id = #{resumeId}
            ORDER BY sort_order, id
            """)
    List<ResumeSkillRow> findSkills(@Param("resumeId") long resumeId);

    @Insert("""
            INSERT INTO applicant_resume
                (applicant_id, title, description, status, is_default, template_code,
                 name, phone, email, target_position, avatar_url, completeness, version)
            VALUES
                (#{applicantId}, #{title}, #{description}, #{status}, 0, #{templateCode},
                 #{name}, #{phone}, #{email}, #{targetPosition}, #{avatarUrl},
                 #{completeness}, 0)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertResume(ResumeInsertRow row);

    @Update("""
            UPDATE applicant_resume
            SET title = #{content.title},
                description = #{content.description},
                template_code = #{content.templateCode},
                name = #{content.name},
                phone = #{content.phone},
                email = #{content.email},
                target_position = #{content.targetPosition},
                avatar_url = #{content.avatarUrl},
                completeness = #{content.completeness},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
              AND version = #{expectedVersion}
            """)
    int replaceRoot(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId,
            @Param("expectedVersion") long expectedVersion,
            @Param("content") ResumeContentCommand content
    );

    @Update("""
            UPDATE applicant_resume
            SET status = #{targetStatus},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
              AND version = #{expectedVersion}
            """)
    int updateStatus(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId,
            @Param("expectedVersion") long expectedVersion,
            @Param("targetStatus") ResumeStatus targetStatus
    );

    @Update("""
            UPDATE applicant_resume
            SET is_default = 0,
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE applicant_id = #{applicantId}
              AND id <> #{targetResumeId}
              AND is_default = 1
            """)
    int clearOtherDefault(
            @Param("applicantId") long applicantId,
            @Param("targetResumeId") long targetResumeId
    );

    @Update("""
            UPDATE applicant_resume
            SET is_default = 1,
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
              AND status = 'ACTIVE'
              AND version = #{expectedVersion}
            """)
    int setDefault(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId,
            @Param("expectedVersion") long expectedVersion
    );

    @Delete("""
            DELETE FROM applicant_resume
            WHERE id = #{resumeId}
              AND applicant_id = #{applicantId}
              AND version = #{expectedVersion}
            """)
    int deleteRoot(
            @Param("applicantId") long applicantId,
            @Param("resumeId") long resumeId,
            @Param("expectedVersion") long expectedVersion
    );

    @Delete("DELETE FROM resume_education WHERE resume_id = #{resumeId}")
    int deleteEducation(@Param("resumeId") long resumeId);

    @Delete("DELETE FROM resume_experience WHERE resume_id = #{resumeId}")
    int deleteExperience(@Param("resumeId") long resumeId);

    @Delete("DELETE FROM resume_skill WHERE resume_id = #{resumeId}")
    int deleteSkills(@Param("resumeId") long resumeId);

    @Insert("""
            INSERT INTO resume_education
                (resume_id, school_name, major_name, degree, start_month, end_month,
                 is_current, description, sort_order)
            VALUES
                (#{resumeId}, #{item.schoolName}, #{item.majorName}, #{item.degree},
                 #{item.startMonth}, #{item.endMonth}, #{item.current},
                 #{item.description}, #{sortOrder})
            """)
    int insertEducation(
            @Param("resumeId") long resumeId,
            @Param("item") ResumeEducationCommand item,
            @Param("sortOrder") int sortOrder
    );

    @Insert("""
            INSERT INTO resume_experience
                (resume_id, company_name, position, employment_type, start_month,
                 end_month, is_current, description, sort_order)
            VALUES
                (#{resumeId}, #{item.companyName}, #{item.position},
                 #{item.employmentType}, #{item.startMonth}, #{item.endMonth},
                 #{item.current}, #{item.description}, #{sortOrder})
            """)
    int insertExperience(
            @Param("resumeId") long resumeId,
            @Param("item") ResumeExperienceCommand item,
            @Param("sortOrder") int sortOrder
    );

    @Insert("""
            INSERT INTO resume_skill
                (resume_id, skill_name, sort_order)
            VALUES
                (#{resumeId}, #{name}, #{sortOrder})
            """)
    int insertSkill(
            @Param("resumeId") long resumeId,
            @Param("name") String name,
            @Param("sortOrder") int sortOrder
    );
}
