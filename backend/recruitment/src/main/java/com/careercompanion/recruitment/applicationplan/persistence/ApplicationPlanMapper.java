package com.careercompanion.recruitment.applicationplan.persistence;

import com.careercompanion.recruitment.applicationplan.application.ApplicationPlanViews;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ApplicationPlanMapper {
    record LinkedJob(long jobId, long companyId, String companyName, String positionTitle) {
    }

    final class NewPlan {
        public Long id;
        public long applicantId;
        public Long companyId;
        public Long jobId;
        public Long resumeId;
        public String companyName;
        public String positionTitle;
        public String status;
        public String remark;
        public java.time.Instant reminderAt;
    }

    @Select("""
            SELECT j.id job_id,j.company_id,c.name company_name,j.title position_title
            FROM job_position j
            JOIN company c ON c.id=j.company_id
            JOIN enterprise_account ea ON ea.company_id=c.id
            WHERE j.id=#{jobId} AND j.lifecycle_status='PUBLISHED'
              AND (j.expires_at IS NULL OR j.expires_at>UTC_TIMESTAMP(3))
              AND c.review_status='APPROVED' AND ea.status='ACTIVE'
            """)
    LinkedJob findVisibleJob(long jobId);

    @Select("""
            SELECT EXISTS(
              SELECT 1 FROM applicant_resume
              WHERE id=#{resumeId} AND applicant_id=#{applicantId}
            )
            """)
    boolean ownsResume(@Param("applicantId") long applicantId,
                       @Param("resumeId") long resumeId);

    @Insert("""
            INSERT INTO application_plan(
              applicant_id,company_id,job_id,resume_id,company_name,position_title,
              status,remark,reminder_at)
            VALUES(
              #{applicantId},#{companyId},#{jobId},#{resumeId},#{companyName},
              #{positionTitle},#{status},#{remark},#{reminderAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(NewPlan plan);

    @Select("""
            SELECT id,company_id,job_id,resume_id,company_name,position_title,status,
              remark,reminder_at,version,created_at,updated_at
            FROM application_plan
            WHERE id=#{id} AND applicant_id=#{applicantId}
            """)
    ApplicationPlanViews.Detail findOwned(@Param("applicantId") long applicantId,
                                          @Param("id") long id);

    @Select("""
            <script>
            SELECT id,company_id,job_id,resume_id,company_name,position_title,status,
              remark,reminder_at,version,created_at,updated_at
            FROM application_plan
            WHERE applicant_id=#{applicantId}
            <if test="status != null">AND status=#{status}</if>
            <if test="keyword != null">
              AND (company_name LIKE CONCAT('%',#{keyword},'%')
                OR position_title LIKE CONCAT('%',#{keyword},'%'))
            </if>
            ORDER BY updated_at DESC,id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<ApplicationPlanViews.Detail> list(
            @Param("applicantId") long applicantId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("size") int size,
            @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM application_plan
            WHERE applicant_id=#{applicantId}
            <if test="status != null">AND status=#{status}</if>
            <if test="keyword != null">
              AND (company_name LIKE CONCAT('%',#{keyword},'%')
                OR position_title LIKE CONCAT('%',#{keyword},'%'))
            </if>
            </script>
            """)
    long count(@Param("applicantId") long applicantId,
               @Param("status") String status,
               @Param("keyword") String keyword);

    @Update("""
            UPDATE application_plan
            SET resume_id=#{resumeId},company_name=#{companyName},
              position_title=#{positionTitle},status=#{status},remark=#{remark},
              reminder_at=#{reminderAt},version=version+1,
              updated_at=CURRENT_TIMESTAMP(3)
            WHERE id=#{id} AND applicant_id=#{applicantId} AND version=#{version}
            """)
    int update(@Param("applicantId") long applicantId,
               @Param("id") long id,
               @Param("resumeId") Long resumeId,
               @Param("companyName") String companyName,
               @Param("positionTitle") String positionTitle,
               @Param("status") String status,
               @Param("remark") String remark,
               @Param("reminderAt") java.time.Instant reminderAt,
               @Param("version") int version);

    @Update("""
            UPDATE application_plan
            SET status=#{status},version=version+1,updated_at=CURRENT_TIMESTAMP(3)
            WHERE id=#{id} AND applicant_id=#{applicantId} AND version=#{version}
            """)
    int updateStatus(@Param("applicantId") long applicantId,
                     @Param("id") long id,
                     @Param("status") String status,
                     @Param("version") int version);

    @Delete("""
            DELETE FROM application_plan
            WHERE id=#{id} AND applicant_id=#{applicantId} AND version=#{version}
            """)
    int delete(@Param("applicantId") long applicantId,
               @Param("id") long id,
               @Param("version") int version);
}
