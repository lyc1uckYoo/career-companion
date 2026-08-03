package com.careercompanion.rag.knowledge.access;

import com.careercompanion.framework.auth.PrincipalType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeAccessMapper extends KnowledgeAccessLookup {

    @Override
    @Select("""
            SELECT b.id
            FROM knowledge_base b
            WHERE b.enabled = 1
              AND (
                    b.visibility = 'AUTHENTICATED'
                    OR (#{principalType} = 'USER'
                        AND b.visibility = 'APPLICANT')
                    OR (#{principalType} = 'ENTERPRISE'
                        AND b.visibility = 'ENTERPRISE')
                    OR (#{principalType} = 'ADMIN'
                        AND b.visibility = 'ADMIN')
                    OR (
                        b.visibility = 'RESTRICTED'
                        AND EXISTS (
                            SELECT 1
                            FROM knowledge_base_acl a
                            WHERE a.knowledge_base_id = b.id
                              AND a.subject_type = #{principalType}
                              AND a.subject_id = #{principalId}
                        )
                    )
              )
            ORDER BY b.id
            """)
    List<Long> visibleBaseIds(
            @Param("principalId") long principalId,
            @Param("principalType") PrincipalType principalType
    );
}
