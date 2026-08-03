package com.careercompanion.recruitment.auth.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface EnterpriseAccountMapper {

    @Select("""
            SELECT id, username, password_hash, password_algorithm, status, version,
                   'ENTERPRISE' AS role_code
            FROM enterprise_account
            WHERE username = #{username}
            """)
    AccountRow findByUsername(@Param("username") String username);

    @Select("""
            SELECT id, username, password_hash, password_algorithm, status, version,
                   'ENTERPRISE' AS role_code
            FROM enterprise_account
            WHERE id = #{id}
            """)
    AccountRow findById(@Param("id") long id);

    @Update("""
            UPDATE enterprise_account
            SET password_hash = #{passwordHash},
                password_algorithm = 'BCRYPT',
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
              AND version = #{version}
              AND password_algorithm = 'LEGACY_MD5'
            """)
    int upgradeLegacyPassword(
            @Param("id") long id,
            @Param("version") int version,
            @Param("passwordHash") String passwordHash
    );
}
