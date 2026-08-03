-- TASK-0039 / MySQL 8.0
-- Source-compatible career AI provider configuration.

CREATE TABLE ai_model_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    provider VARCHAR(32) NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    api_key_ciphertext VARCHAR(1000) NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    current_marker TINYINT
        GENERATED ALWAYS AS (CASE WHEN is_current = TRUE THEN 1 ELSE NULL END) STORED,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_model_provider_name (provider, model_name),
    UNIQUE KEY uk_ai_model_single_current (current_marker),
    CONSTRAINT chk_ai_model_provider
        CHECK (provider IN ('gemini', 'deepseek', 'qwen')),
    CONSTRAINT chk_ai_model_name
        CHECK (CHAR_LENGTH(TRIM(model_name)) BETWEEN 1 AND 100),
    CONSTRAINT chk_ai_model_base_url
        CHECK (CHAR_LENGTH(TRIM(base_url)) BETWEEN 8 AND 500),
    CONSTRAINT chk_ai_model_current_enabled
        CHECK (is_current = FALSE OR enabled = TRUE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO ai_model_config (
    provider, model_name, base_url, enabled, is_current
) VALUES
    ('gemini', 'gemini-2.0-flash',
     'https://generativelanguage.googleapis.com/v1beta', FALSE, FALSE),
    ('deepseek', 'deepseek-chat',
     'https://api.deepseek.com/v1/chat/completions', FALSE, FALSE),
    ('qwen', 'qwen-plus',
     'https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions', FALSE, FALSE);
