package com.careercompanion.rag.knowledge.search;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeSearchMapper {

    @Select("""
            <script>
            SELECT c.id AS chunk_id, c.knowledge_base_id, c.document_id,
                   c.document_version_id, c.chunk_index, c.content,
                   d.name AS document_name, d.source_url,
                   b.name AS knowledge_base_name,
                   (1.0 + LEAST(0.2, CHAR_LENGTH(#{query})
                       / GREATEST(CHAR_LENGTH(c.content), 1))) AS score
            FROM knowledge_document_chunk c
            JOIN knowledge_document d
              ON d.id = c.document_id
             AND d.current_version_id = c.document_version_id
             AND d.status = 'INDEXED'
            JOIN knowledge_base b
              ON b.id = c.knowledge_base_id AND b.enabled = 1
            WHERE c.enabled = 1
              AND LOCATE(#{query}, c.content) &gt; 0
            <if test="knowledgeBaseIds != null and !knowledgeBaseIds.isEmpty()">
              AND c.knowledge_base_id IN
              <foreach collection="knowledgeBaseIds" item="id"
                       open="(" separator="," close=")">#{id}</foreach>
            </if>
            ORDER BY score DESC, c.chunk_index ASC
            LIMIT #{limit}
            </script>
            """)
    List<SearchRow> exact(
            @Param("query") String query,
            @Param("knowledgeBaseIds") List<Long> knowledgeBaseIds,
            @Param("limit") int limit
    );

    @Select("""
            <script>
            SELECT c.id AS chunk_id, c.knowledge_base_id, c.document_id,
                   c.document_version_id, c.chunk_index, c.content,
                   d.name AS document_name, d.source_url,
                   b.name AS knowledge_base_name,
                   MATCH(c.content) AGAINST(#{query} IN NATURAL LANGUAGE MODE)
                       AS score
            FROM knowledge_document_chunk c
            JOIN knowledge_document d
              ON d.id = c.document_id
             AND d.current_version_id = c.document_version_id
             AND d.status = 'INDEXED'
            JOIN knowledge_base b
              ON b.id = c.knowledge_base_id AND b.enabled = 1
            WHERE c.enabled = 1
              AND MATCH(c.content)
                  AGAINST(#{query} IN NATURAL LANGUAGE MODE)
            <if test="knowledgeBaseIds != null and !knowledgeBaseIds.isEmpty()">
              AND c.knowledge_base_id IN
              <foreach collection="knowledgeBaseIds" item="id"
                       open="(" separator="," close=")">#{id}</foreach>
            </if>
            ORDER BY score DESC
            LIMIT #{limit}
            </script>
            """)
    List<SearchRow> keyword(
            @Param("query") String query,
            @Param("knowledgeBaseIds") List<Long> knowledgeBaseIds,
            @Param("limit") int limit
    );

    @Select("""
            <script>
            SELECT c.id AS chunk_id, c.knowledge_base_id, c.document_id,
                   c.document_version_id, c.chunk_index, c.content,
                   d.name AS document_name, d.source_url,
                   b.name AS knowledge_base_name, 0.0 AS score
            FROM knowledge_document_chunk c
            JOIN knowledge_document d
              ON d.id = c.document_id
             AND d.current_version_id = c.document_version_id
             AND d.status = 'INDEXED'
            JOIN knowledge_base b
              ON b.id = c.knowledge_base_id AND b.enabled = 1
            WHERE c.enabled = 1
              AND c.id IN
              <foreach collection="chunkIds" item="id"
                       open="(" separator="," close=")">#{id}</foreach>
              AND c.knowledge_base_id IN
              <foreach collection="knowledgeBaseIds" item="id"
                       open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<SearchRow> activeByIds(
            @Param("chunkIds") List<String> chunkIds,
            @Param("knowledgeBaseIds") List<Long> knowledgeBaseIds
    );

    record SearchRow(
            String chunkId,
            long knowledgeBaseId,
            long documentId,
            long documentVersionId,
            int chunkIndex,
            String content,
            String documentName,
            String sourceUrl,
            String knowledgeBaseName,
            double score
    ) {
    }
}
