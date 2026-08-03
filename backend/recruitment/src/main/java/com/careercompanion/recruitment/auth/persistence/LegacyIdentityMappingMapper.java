package com.careercompanion.recruitment.auth.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface LegacyIdentityMappingMapper {

    @Select("""
            SELECT COUNT(*) > 0
            FROM legacy_identity_mapping
            WHERE principal_type = #{principalType}
              AND principal_id = #{principalId}
              AND credential_state = 'RESET_REQUIRED'
            """)
    boolean requiresPasswordReset(
            @Param("principalType") PrincipalType principalType,
            @Param("principalId") long principalId
    );
}
