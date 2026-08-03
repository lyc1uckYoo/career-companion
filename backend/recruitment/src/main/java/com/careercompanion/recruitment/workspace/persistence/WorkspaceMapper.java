package com.careercompanion.recruitment.workspace.persistence;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface WorkspaceMapper {

    @Select("""
            SELECT ja.id AS application_id, ja.status AS application_status,
                   ja.job_id, ja.job_title_snapshot AS job_title,
                   ja.company_id, ja.company_name_snapshot AS company_name,
                   aw.remark, aw.reminder_at, aw.recap_outcome,
                   aw.recap_completed_at, aw.version AS workspace_version
            FROM job_application ja
            LEFT JOIN application_workspace aw ON aw.application_id = ja.id
            WHERE ja.applicant_id = #{applicantId}
              AND ja.id = #{applicationId}
            """)
    WorkspaceRow findOwned(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId
    );

    @Select("""
            SELECT ja.id AS application_id, ja.status AS application_status,
                   ja.job_id, ja.job_title_snapshot AS job_title,
                   ja.company_id, ja.company_name_snapshot AS company_name,
                   aw.remark, aw.reminder_at, aw.recap_outcome,
                   aw.recap_completed_at, aw.version AS workspace_version
            FROM job_application ja
            LEFT JOIN application_workspace aw ON aw.application_id = ja.id
            WHERE ja.applicant_id = #{applicantId}
              AND ja.id = #{applicationId}
            FOR UPDATE
            """)
    WorkspaceRow findOwnedForUpdate(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId
    );

    @Insert("""
            INSERT INTO application_workspace (
                application_id, remark, reminder_at, version
            ) VALUES (
                #{applicationId}, #{remark}, #{reminderAt}, 1
            )
            """)
    int insertWorkspace(
            @Param("applicationId") long applicationId,
            @Param("remark") String remark,
            @Param("reminderAt") Instant reminderAt
    );

    @Update({
            "<script>",
            "UPDATE application_workspace",
            "<set>",
            "<if test='remarkPresent'>remark = #{remark,jdbcType=VARCHAR},</if>",
            "<if test='reminderPresent'>reminder_at = #{reminderAt,jdbcType=TIMESTAMP},</if>",
            "version = version + 1,",
            "updated_at = CURRENT_TIMESTAMP(3)",
            "</set>",
            "WHERE application_id = #{applicationId}",
            "AND version = #{version}",
            "</script>"
    })
    int updateWorkspace(
            @Param("applicationId") long applicationId,
            @Param("version") int version,
            @Param("remarkPresent") boolean remarkPresent,
            @Param("remark") String remark,
            @Param("reminderPresent") boolean reminderPresent,
            @Param("reminderAt") Instant reminderAt
    );

    @Insert("""
            INSERT INTO application_workspace (
                application_id, reminder_at, recap_outcome,
                recap_completed_at, version
            ) VALUES (
                #{applicationId}, NULL, #{outcome}, #{completedAt}, 1
            )
            """)
    int insertRecap(
            @Param("applicationId") long applicationId,
            @Param("outcome") String outcome,
            @Param("completedAt") Instant completedAt
    );

    @Update("""
            UPDATE application_workspace
            SET recap_outcome = #{outcome},
                recap_completed_at = #{completedAt},
                reminder_at = NULL,
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE application_id = #{applicationId}
              AND version = #{version}
              AND recap_outcome IS NULL
            """)
    int completeRecap(
            @Param("applicationId") long applicationId,
            @Param("version") int version,
            @Param("outcome") String outcome,
            @Param("completedAt") Instant completedAt
    );

    @Select("""
            SELECT n.id, n.content, n.version, n.created_at, n.updated_at
            FROM application_note n
            JOIN job_application ja ON ja.id = n.application_id
            WHERE ja.applicant_id = #{applicantId}
              AND n.application_id = #{applicationId}
            ORDER BY n.created_at ASC, n.id ASC
            """)
    List<NoteRow> findNotes(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId
    );

    @Insert("""
            INSERT INTO application_note (application_id, content)
            VALUES (#{applicationId}, #{content})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertNote(NewNoteRow row);

    @Select("""
            SELECT n.id, n.application_id, n.content, n.version,
                   n.created_at, n.updated_at
            FROM application_note n
            JOIN job_application ja ON ja.id = n.application_id
            WHERE ja.applicant_id = #{applicantId}
              AND n.application_id = #{applicationId}
              AND n.id = #{noteId}
            """)
    OwnedNoteRow findOwnedNote(
            @Param("applicantId") long applicantId,
            @Param("applicationId") long applicationId,
            @Param("noteId") long noteId
    );

    @Update("""
            UPDATE application_note
            SET content = #{content},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{noteId}
              AND application_id = #{applicationId}
              AND version = #{version}
            """)
    int updateNote(
            @Param("applicationId") long applicationId,
            @Param("noteId") long noteId,
            @Param("content") String content,
            @Param("version") int version
    );

    @Delete("""
            DELETE FROM application_note
            WHERE id = #{noteId}
              AND application_id = #{applicationId}
              AND version = #{version}
            """)
    int deleteNote(
            @Param("applicationId") long applicationId,
            @Param("noteId") long noteId,
            @Param("version") int version
    );

    @Select("""
            SELECT status, COUNT(*) AS count
            FROM job_application
            WHERE applicant_id = #{applicantId}
            GROUP BY status
            """)
    List<StatusCountRow> countStatuses(@Param("applicantId") long applicantId);

    @Select("""
            SELECT COUNT(*)
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND submitted_at >= #{start}
              AND submitted_at < #{end}
            """)
    long countSubmittedBetween(
            @Param("applicantId") long applicantId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Select("""
            SELECT COUNT(*)
            FROM interview_schedule
            WHERE applicant_id = #{applicantId}
              AND status = 'SCHEDULED'
              AND scheduled_start_at >= #{now}
            """)
    long countScheduledInterviews(
            @Param("applicantId") long applicantId,
            @Param("now") Instant now
    );

    @Select("""
            SELECT i.id AS interview_id, i.application_id,
                   ja.job_title_snapshot AS job_title,
                   ja.company_name_snapshot AS company_name,
                   i.scheduled_start_at, i.method
            FROM interview_schedule i
            JOIN job_application ja ON ja.id = i.application_id
            WHERE i.applicant_id = #{applicantId}
              AND i.status = 'SCHEDULED'
              AND i.scheduled_start_at >= #{now}
            ORDER BY i.scheduled_start_at ASC, i.id ASC
            LIMIT 1
            """)
    NextInterviewRow findNextInterview(
            @Param("applicantId") long applicantId,
            @Param("now") Instant now
    );

    @Select("""
            SELECT COUNT(*)
            FROM applicant_job_collection
            WHERE applicant_id = #{applicantId}
              AND active = TRUE
            """)
    long countFavorites(@Param("applicantId") long applicantId);

    @Select("""
            SELECT COUNT(*)
            FROM applicant_job_collection
            WHERE applicant_id = #{applicantId}
              AND active = TRUE
              AND updated_at >= #{since}
            """)
    long countNewFavorites(
            @Param("applicantId") long applicantId,
            @Param("since") Instant since
    );

    @Select("""
            SELECT id AS application_id, status,
                   job_title_snapshot AS job_title,
                   company_name_snapshot AS company_name,
                   updated_at
            FROM job_application
            WHERE applicant_id = #{applicantId}
            ORDER BY updated_at DESC, id DESC
            LIMIT 3
            """)
    List<RecentApplicationRow> findRecent(@Param("applicantId") long applicantId);

    @Select("""
            SELECT ja.id AS application_id, ja.status,
                   ja.job_title_snapshot AS job_title,
                   ja.company_name_snapshot AS company_name,
                   aw.reminder_at
            FROM application_workspace aw
            JOIN job_application ja ON ja.id = aw.application_id
            WHERE ja.applicant_id = #{applicantId}
              AND aw.recap_completed_at IS NULL
              AND aw.reminder_at >= #{now}
            ORDER BY aw.reminder_at ASC, aw.application_id ASC
            LIMIT 10
            """)
    List<ReminderRow> findReminders(
            @Param("applicantId") long applicantId,
            @Param("now") Instant now
    );

    @Select("""
            SELECT DATE(DATE_ADD(submitted_at, INTERVAL 8 HOUR)) AS day,
                   COUNT(*) AS count
            FROM job_application
            WHERE applicant_id = #{applicantId}
              AND submitted_at >= #{start}
              AND submitted_at < #{end}
            GROUP BY DATE(DATE_ADD(submitted_at, INTERVAL 8 HOUR))
            ORDER BY day ASC
            """)
    List<TrendRow> findTrend(
            @Param("applicantId") long applicantId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Select({
            "<script>",
            "SELECT ja.id AS application_id, ja.status AS application_status,",
            "ja.job_title_snapshot AS job_title,",
            "ja.company_name_snapshot AS company_name,",
            "aw.recap_outcome AS outcome, aw.recap_completed_at AS completed_at,",
            "aw.remark",
            "FROM application_workspace aw",
            "JOIN job_application ja ON ja.id = aw.application_id",
            "WHERE ja.applicant_id = #{applicantId}",
            "AND aw.recap_completed_at IS NOT NULL",
            "<if test='outcome != null'>AND aw.recap_outcome = #{outcome}</if>",
            "<if test='keyword != null'>",
            "AND (ja.job_title_snapshot LIKE CONCAT('%', #{keyword}, '%') ESCAPE '='",
            "OR ja.company_name_snapshot LIKE CONCAT('%', #{keyword}, '%') ESCAPE '=')",
            "</if>",
            "ORDER BY aw.recap_completed_at DESC, aw.application_id DESC",
            "LIMIT #{size} OFFSET #{offset}",
            "</script>"
    })
    List<RecapRow> findRecaps(
            @Param("applicantId") long applicantId,
            @Param("outcome") String outcome,
            @Param("keyword") String keyword,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select({
            "<script>",
            "SELECT COUNT(*)",
            "FROM application_workspace aw",
            "JOIN job_application ja ON ja.id = aw.application_id",
            "WHERE ja.applicant_id = #{applicantId}",
            "AND aw.recap_completed_at IS NOT NULL",
            "<if test='outcome != null'>AND aw.recap_outcome = #{outcome}</if>",
            "<if test='keyword != null'>",
            "AND (ja.job_title_snapshot LIKE CONCAT('%', #{keyword}, '%') ESCAPE '='",
            "OR ja.company_name_snapshot LIKE CONCAT('%', #{keyword}, '%') ESCAPE '=')",
            "</if>",
            "</script>"
    })
    long countRecaps(
            @Param("applicantId") long applicantId,
            @Param("outcome") String outcome,
            @Param("keyword") String keyword
    );

    @Select("""
            SELECT COUNT(*)
            FROM application_workspace aw
            JOIN job_application ja ON ja.id = aw.application_id
            WHERE ja.applicant_id = #{applicantId}
              AND aw.recap_completed_at IS NOT NULL
            """)
    long countCompletedRecaps(@Param("applicantId") long applicantId);

    @Select("""
            SELECT COUNT(*)
            FROM application_workspace aw
            JOIN job_application ja ON ja.id = aw.application_id
            WHERE ja.applicant_id = #{applicantId}
              AND aw.recap_outcome = 'ONBOARDED'
            """)
    long countOnboardedRecaps(@Param("applicantId") long applicantId);

    @Select("""
            SELECT COUNT(DISTINCT ja.id)
            FROM application_workspace aw
            JOIN job_application ja ON ja.id = aw.application_id
            JOIN application_event_record event ON event.application_id = ja.id
            WHERE ja.applicant_id = #{applicantId}
              AND aw.recap_completed_at IS NOT NULL
              AND event.after_status = 'OFFER'
            """)
    long countRecapsWithOffer(@Param("applicantId") long applicantId);

    record WorkspaceRow(
            long applicationId,
            String applicationStatus,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            String remark,
            Instant reminderAt,
            String recapOutcome,
            Instant recapCompletedAt,
            Integer workspaceVersion
    ) {
    }

    record NoteRow(long id, String content, int version, Instant createdAt, Instant updatedAt) {
    }

    final class NewNoteRow {
        private Long id;
        private final long applicationId;
        private final String content;

        public NewNoteRow(long applicationId, String content) {
            this.applicationId = applicationId;
            this.content = content;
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

        public String getContent() {
            return content;
        }
    }

    record OwnedNoteRow(
            long id,
            long applicationId,
            String content,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record StatusCountRow(String status, long count) {
    }

    record NextInterviewRow(
            long interviewId,
            long applicationId,
            String jobTitle,
            String companyName,
            Instant scheduledStartAt,
            String method
    ) {
    }

    record RecentApplicationRow(
            long applicationId,
            String status,
            String jobTitle,
            String companyName,
            Instant updatedAt
    ) {
    }

    record ReminderRow(
            long applicationId,
            String status,
            String jobTitle,
            String companyName,
            Instant reminderAt
    ) {
    }

    record TrendRow(LocalDate day, long count) {
    }

    record RecapRow(
            long applicationId,
            String applicationStatus,
            String jobTitle,
            String companyName,
            String outcome,
            Instant completedAt,
            String remark
    ) {
    }
}
