package com.careercompanion.recruitment.ai.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AiModelConfigMapper {

    String COLUMNS = """
            SELECT id, provider, model_name, base_url, api_key_ciphertext,
                   enabled, is_current, created_at, updated_at
            FROM ai_model_config
            """;

    @Select(COLUMNS + " ORDER BY provider, model_name, id")
    List<ModelRow> findAll();

    @Select(COLUMNS + """
            WHERE provider = #{provider} AND model_name = #{modelName}
            """)
    ModelRow findByProviderAndModel(
            @Param("provider") String provider,
            @Param("modelName") String modelName
    );

    @Select(COLUMNS + """
            WHERE enabled = TRUE AND is_current = TRUE
            LIMIT 1
            """)
    ModelRow findCurrent();

    @Select("SELECT id FROM ai_model_config ORDER BY id FOR UPDATE")
    List<Long> lockAll();

    @Insert("""
            INSERT INTO ai_model_config (
                provider, model_name, base_url, api_key_ciphertext,
                enabled, is_current
            ) VALUES (
                #{provider}, #{modelName}, #{baseUrl}, #{apiKeyCiphertext},
                #{enabled}, FALSE
            )
            """)
    int insert(
            @Param("provider") String provider,
            @Param("modelName") String modelName,
            @Param("baseUrl") String baseUrl,
            @Param("apiKeyCiphertext") String apiKeyCiphertext,
            @Param("enabled") boolean enabled
    );

    @Update("""
            UPDATE ai_model_config
            SET base_url = #{baseUrl},
                api_key_ciphertext = COALESCE(
                    #{apiKeyCiphertext}, api_key_ciphertext
                ),
                enabled = #{enabled}
            WHERE id = #{id}
            """)
    int update(
            @Param("id") long id,
            @Param("baseUrl") String baseUrl,
            @Param("apiKeyCiphertext") String apiKeyCiphertext,
            @Param("enabled") boolean enabled
    );

    @Update("UPDATE ai_model_config SET is_current = FALSE WHERE is_current = TRUE")
    int clearCurrent();

    @Update("""
            UPDATE ai_model_config
            SET is_current = TRUE
            WHERE id = #{id} AND enabled = TRUE
            """)
    int setCurrent(@Param("id") long id);

    record ModelRow(
            long id,
            String provider,
            String modelName,
            String baseUrl,
            String apiKeyCiphertext,
            boolean enabled,
            boolean isCurrent,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}
