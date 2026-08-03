package com.careercompanion.recruitment.account.admin.persistence;

import com.careercompanion.recruitment.account.admin.application.AdminAccountQueries;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface AdminAccountOperationsMapper {

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM applicant_account
            <where>
                <if test="query.status != null">
                    AND status = #{query.status}
                </if>
                <if test="query.keyword != null">
                    AND (username LIKE CONCAT('%', #{query.keyword}, '%')
                         OR nickname LIKE CONCAT('%', #{query.keyword}, '%'))
                </if>
            </where>
            </script>
            """)
    long countUsers(@Param("query") AdminAccountQueries.User query);

    @Select("""
            <script>
            SELECT id, username, nickname, status, version, created_at, updated_at
            FROM applicant_account
            <where>
                <if test="query.status != null">
                    AND status = #{query.status}
                </if>
                <if test="query.keyword != null">
                    AND (username LIKE CONCAT('%', #{query.keyword}, '%')
                         OR nickname LIKE CONCAT('%', #{query.keyword}, '%'))
                </if>
            </where>
            ORDER BY updated_at DESC, id DESC
            LIMIT #{query.size} OFFSET #{query.offset}
            </script>
            """)
    List<UserRow> findUsers(@Param("query") AdminAccountQueries.User query);

    @Select("""
            SELECT id, username, nickname, status, version, created_at, updated_at
            FROM applicant_account
            WHERE id = #{id}
            """)
    UserRow findUser(@Param("id") long id);

    @Select("""
            SELECT id, username, nickname, status, version, created_at, updated_at
            FROM applicant_account
            WHERE id = #{id}
            FOR UPDATE
            """)
    UserRow findUserForUpdate(@Param("id") long id);

    @Select("""
            SELECT
                COUNT(*) AS total,
                SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END) AS active,
                SUM(CASE WHEN status = 'DISABLED' THEN 1 ELSE 0 END) AS disabled,
                SUM(CASE WHEN created_at >= #{since} THEN 1 ELSE 0 END)
                    AS new_last7_days
            FROM applicant_account
            """)
    UserStatisticsRow userStatistics(@Param("since") Instant since);

    @Update("""
            UPDATE applicant_account
            SET status = #{status},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
              AND version = #{version}
            """)
    int updateUserStatus(
            @Param("id") long id,
            @Param("status") String status,
            @Param("version") int version
    );

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM admin_account
            <where>
                <if test="query.status != null">
                    AND status = #{query.status}
                </if>
                <if test="query.roleCode != null">
                    AND role_code = #{query.roleCode}
                </if>
                <if test="query.keyword != null">
                    AND (username LIKE CONCAT('%', #{query.keyword}, '%')
                         OR nickname LIKE CONCAT('%', #{query.keyword}, '%'))
                </if>
            </where>
            </script>
            """)
    long countAdmins(@Param("query") AdminAccountQueries.Admin query);

    @Select("""
            <script>
            SELECT id, username, password_hash, nickname, role_code, status,
                   phone, email, version, created_at, updated_at
            FROM admin_account
            <where>
                <if test="query.status != null">
                    AND status = #{query.status}
                </if>
                <if test="query.roleCode != null">
                    AND role_code = #{query.roleCode}
                </if>
                <if test="query.keyword != null">
                    AND (username LIKE CONCAT('%', #{query.keyword}, '%')
                         OR nickname LIKE CONCAT('%', #{query.keyword}, '%'))
                </if>
            </where>
            ORDER BY updated_at DESC, id DESC
            LIMIT #{query.size} OFFSET #{query.offset}
            </script>
            """)
    List<AdminRow> findAdmins(@Param("query") AdminAccountQueries.Admin query);

    @Select("""
            SELECT id, username, password_hash, nickname, role_code, status,
                   phone, email, version, created_at, updated_at
            FROM admin_account
            WHERE id = #{id}
            """)
    AdminRow findAdmin(@Param("id") long id);

    @Select("""
            SELECT id, username, password_hash, nickname, role_code, status,
                   phone, email, version, created_at, updated_at
            FROM admin_account
            WHERE id = #{id}
            FOR UPDATE
            """)
    AdminRow findAdminForUpdate(@Param("id") long id);

    @Select("""
            SELECT id, username, password_hash, nickname, role_code, status,
                   phone, email, version, created_at, updated_at
            FROM admin_account
            WHERE role_code = 'SUPER_ADMIN'
              AND status = 'ACTIVE'
            ORDER BY id ASC
            FOR UPDATE
            """)
    List<AdminRow> lockActiveSuperAdmins();

    @Insert("""
            INSERT INTO admin_account (
                username, password_hash, password_algorithm, nickname,
                role_code, status, phone, email, version
            ) VALUES (
                #{username}, #{passwordHash}, 'BCRYPT', #{nickname},
                #{roleCode}, 'ACTIVE', #{phone}, #{email}, 0
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAdmin(NewAdminRow row);

    @Update("""
            UPDATE admin_account
            SET nickname = #{nickname},
                role_code = #{roleCode},
                phone = #{phone},
                email = #{email},
                password_hash = COALESCE(#{passwordHash}, password_hash),
                password_algorithm = 'BCRYPT',
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
              AND version = #{version}
            """)
    int updateAdmin(
            @Param("id") long id,
            @Param("nickname") String nickname,
            @Param("roleCode") String roleCode,
            @Param("phone") String phone,
            @Param("email") String email,
            @Param("passwordHash") String passwordHash,
            @Param("version") int version
    );

    @Update("""
            UPDATE admin_account
            SET status = #{status},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
              AND version = #{version}
            """)
    int updateAdminStatus(
            @Param("id") long id,
            @Param("status") String status,
            @Param("version") int version
    );

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM operation_log
            <where>
                <if test="query.actorType != null">
                    AND actor_type = #{query.actorType}
                </if>
                <if test="query.module != null">
                    AND module = #{query.module}
                </if>
                <if test="query.action != null">
                    AND action = #{query.action}
                </if>
                <if test="query.result != null">
                    AND result = #{query.result}
                </if>
                <if test="query.begin != null">
                    AND occurred_at &gt;= #{query.begin}
                    AND occurred_at &lt; #{query.end}
                </if>
            </where>
            </script>
            """)
    long countLogs(@Param("query") AdminAccountQueries.Logs query);

    @Select("""
            <script>
            SELECT id, actor_type, actor_id, module, action, target_type,
                   target_id, result, error_code, duration_ms, trace_id,
                   occurred_at
            FROM operation_log
            <where>
                <if test="query.actorType != null">
                    AND actor_type = #{query.actorType}
                </if>
                <if test="query.module != null">
                    AND module = #{query.module}
                </if>
                <if test="query.action != null">
                    AND action = #{query.action}
                </if>
                <if test="query.result != null">
                    AND result = #{query.result}
                </if>
                <if test="query.begin != null">
                    AND occurred_at &gt;= #{query.begin}
                    AND occurred_at &lt; #{query.end}
                </if>
            </where>
            ORDER BY occurred_at DESC, id DESC
            LIMIT #{query.size} OFFSET #{query.offset}
            </script>
            """)
    List<OperationLogRow> findLogs(@Param("query") AdminAccountQueries.Logs query);

    record UserRow(
            long id,
            String username,
            String nickname,
            String status,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record UserStatisticsRow(
            long total,
            long active,
            long disabled,
            long newLast7Days
    ) {
    }

    record AdminRow(
            long id,
            String username,
            String passwordHash,
            String nickname,
            String roleCode,
            String status,
            String phone,
            String email,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record OperationLogRow(
            long id,
            String actorType,
            Long actorId,
            String module,
            String action,
            String targetType,
            Long targetId,
            String result,
            String errorCode,
            long durationMs,
            String traceId,
            Instant occurredAt
    ) {
    }

    final class NewAdminRow {
        private Long id;
        private final String username;
        private final String passwordHash;
        private final String nickname;
        private final String roleCode;
        private final String phone;
        private final String email;

        public NewAdminRow(
                String username,
                String passwordHash,
                String nickname,
                String roleCode,
                String phone,
                String email
        ) {
            this.username = username;
            this.passwordHash = passwordHash;
            this.nickname = nickname;
            this.roleCode = roleCode;
            this.phone = phone;
            this.email = email;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getUsername() { return username; }
        public String getPasswordHash() { return passwordHash; }
        public String getNickname() { return nickname; }
        public String getRoleCode() { return roleCode; }
        public String getPhone() { return phone; }
        public String getEmail() { return email; }
    }
}
