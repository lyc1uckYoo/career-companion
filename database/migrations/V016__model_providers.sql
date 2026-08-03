-- Keep only the two approved LLM providers for career AI and future Agent use.

ALTER TABLE ai_model_config
    DROP CHECK chk_ai_model_provider;

DELETE FROM ai_model_config
WHERE provider IN ('gemini', 'deepseek');

DELETE FROM ai_model_config
WHERE provider = 'qwen'
  AND model_name <> 'qwen-plus';

UPDATE ai_model_config
SET provider = 'bailian',
    model_name = 'qwen3.7-flash',
    base_url = 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    updated_at = CURRENT_TIMESTAMP(3)
WHERE provider = 'qwen'
  AND model_name = 'qwen-plus';

INSERT INTO ai_model_config (
    provider, model_name, base_url, enabled, is_current
) VALUES (
    'volcengine',
    'doubao-seed-2.1-turbo',
    'https://ark.cn-beijing.volces.com/api/coding/v3',
    FALSE,
    FALSE
)
ON DUPLICATE KEY UPDATE
    base_url = VALUES(base_url),
    updated_at = CURRENT_TIMESTAMP(3);

ALTER TABLE ai_model_config
    ADD CONSTRAINT chk_ai_model_provider
        CHECK (provider IN ('bailian', 'volcengine'));
