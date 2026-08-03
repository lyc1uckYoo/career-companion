ALTER TABLE ai_model_config
    DROP CHECK chk_ai_model_provider;

DELETE FROM ai_model_config
WHERE provider = 'volcengine';

DELETE FROM ai_model_config
WHERE provider = 'bailian'
  AND model_name <> 'qwen3.7-flash';

UPDATE ai_model_config
SET provider = 'qwen',
    model_name = 'qwen-plus',
    base_url = 'https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions',
    updated_at = CURRENT_TIMESTAMP(3)
WHERE provider = 'bailian'
  AND model_name = 'qwen3.7-flash';

INSERT IGNORE INTO ai_model_config (
    provider, model_name, base_url, enabled, is_current
) VALUES
    ('gemini', 'gemini-2.0-flash',
     'https://generativelanguage.googleapis.com/v1beta', FALSE, FALSE),
    ('deepseek', 'deepseek-chat',
     'https://api.deepseek.com/v1/chat/completions', FALSE, FALSE);

ALTER TABLE ai_model_config
    ADD CONSTRAINT chk_ai_model_provider
        CHECK (provider IN ('gemini', 'deepseek', 'qwen'));
