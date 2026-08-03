package com.careercompanion.recruitment.auth.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminAccountMapper {

    @Select("""
            SELECT id, username, password_hash, password_algorithm, status, role_code, version
            FROM admin_account
            WHERE username = #{username}
            """)
    AccountRow findByUsername(@Param("username") String username);

    @Select("""
            SELECT id, username, password_hash, password_algorithm, status, role_code, version
            FROM admin_account
            WHERE id = #{id}
            """)
    AccountRow findById(@Param("id") long id);
}
