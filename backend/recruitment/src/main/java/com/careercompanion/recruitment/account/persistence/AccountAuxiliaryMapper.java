package com.careercompanion.recruitment.account.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

@Mapper
public interface AccountAuxiliaryMapper {

    @Select("""
            SELECT id, username, password_hash, password_algorithm,
                   nickname, phone, email, status, version, created_at, updated_at
            FROM applicant_account
            WHERE (#{contactType} = 'PHONE'
                   AND (phone = #{contact} OR phone = #{legacyContact}))
               OR (#{contactType} = 'EMAIL' AND email = #{contact})
            LIMIT 1
            """)
    ApplicantRow findApplicantByContact(
            @Param("contactType") String contactType,
            @Param("contact") String contact,
            @Param("legacyContact") String legacyContact
    );

    @Select("""
            SELECT id, username, password_hash, password_algorithm,
                   nickname, phone, email, status, version, created_at, updated_at
            FROM applicant_account
            WHERE id = #{id}
            """)
    ApplicantRow findApplicant(@Param("id") long id);

    @Select("""
            SELECT id, username, password_hash, password_algorithm,
                   nickname, phone, email, status, version, created_at, updated_at
            FROM applicant_account
            WHERE id = #{id}
            FOR UPDATE
            """)
    ApplicantRow findApplicantForUpdate(@Param("id") long id);

    @Insert("""
            INSERT INTO applicant_account (
                username, password_hash, password_algorithm,
                nickname, phone, email, status, version
            ) VALUES (
                #{username}, #{passwordHash}, 'BCRYPT',
                #{nickname}, #{phone}, #{email}, 'ACTIVE', 0
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertApplicant(NewApplicantRow row);

    @Update("""
            UPDATE applicant_account
            SET password_hash = #{passwordHash},
                password_algorithm = 'BCRYPT',
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
              AND version = #{version}
            """)
    int updateApplicantPassword(
            @Param("id") long id,
            @Param("version") int version,
            @Param("passwordHash") String passwordHash
    );

    @Insert("""
            INSERT INTO company (name, review_status, profile_version)
            VALUES (#{name}, 'DRAFT', 0)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCompany(NewCompanyRow row);

    @Insert("""
            INSERT INTO enterprise_account (
                username, password_hash, password_algorithm,
                company_id, status, version
            ) VALUES (
                #{username}, #{passwordHash}, 'BCRYPT',
                #{companyId}, 'PENDING_REVIEW', 0
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertEnterprise(NewEnterpriseRow row);

    @Select("""
            SELECT ea.id, ea.username, ea.status, ea.version, ea.company_id,
                   c.name AS company_name, c.review_status,
                   ea.created_at
            FROM enterprise_account ea
            JOIN company c ON c.id = ea.company_id
            WHERE ea.id = #{id}
            """)
    EnterpriseRegistrationRow findEnterpriseRegistration(@Param("id") long id);

    record ApplicantRow(
            long id,
            String username,
            String passwordHash,
            String passwordAlgorithm,
            String nickname,
            String phone,
            String email,
            String status,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record EnterpriseRegistrationRow(
            long id,
            String username,
            String status,
            int version,
            long companyId,
            String companyName,
            String reviewStatus,
            Instant createdAt
    ) {
    }

    final class NewApplicantRow {
        private Long id;
        private final String username;
        private final String passwordHash;
        private final String nickname;
        private final String phone;
        private final String email;

        public NewApplicantRow(
                String username,
                String passwordHash,
                String nickname,
                String phone,
                String email
        ) {
            this.username = username;
            this.passwordHash = passwordHash;
            this.nickname = nickname;
            this.phone = phone;
            this.email = email;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getUsername() { return username; }
        public String getPasswordHash() { return passwordHash; }
        public String getNickname() { return nickname; }
        public String getPhone() { return phone; }
        public String getEmail() { return email; }
    }

    final class NewCompanyRow {
        private Long id;
        private final String name;

        public NewCompanyRow(String name) {
            this.name = name;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
    }

    final class NewEnterpriseRow {
        private Long id;
        private final String username;
        private final String passwordHash;
        private final long companyId;

        public NewEnterpriseRow(String username, String passwordHash, long companyId) {
            this.username = username;
            this.passwordHash = passwordHash;
            this.companyId = companyId;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getUsername() { return username; }
        public String getPasswordHash() { return passwordHash; }
        public long getCompanyId() { return companyId; }
    }
}
