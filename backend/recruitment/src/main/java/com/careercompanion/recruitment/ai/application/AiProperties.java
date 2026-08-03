package com.careercompanion.recruitment.ai.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "career-companion.ai")
public class AiProperties {

    private String encryptionSecret = "";
    private String bailianApiKey = "";
    private String volcengineApiKey = "";

    public String getEncryptionSecret() {
        return encryptionSecret;
    }

    public void setEncryptionSecret(String encryptionSecret) {
        this.encryptionSecret = encryptionSecret == null ? "" : encryptionSecret;
    }

    public String getBailianApiKey() {
        return bailianApiKey;
    }

    public void setBailianApiKey(String bailianApiKey) {
        this.bailianApiKey = bailianApiKey == null ? "" : bailianApiKey;
    }

    public String getVolcengineApiKey() {
        return volcengineApiKey;
    }

    public void setVolcengineApiKey(String volcengineApiKey) {
        this.volcengineApiKey =
                volcengineApiKey == null ? "" : volcengineApiKey;
    }
}
