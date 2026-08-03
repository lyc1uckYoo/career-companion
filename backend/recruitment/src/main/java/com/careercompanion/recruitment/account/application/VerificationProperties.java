package com.careercompanion.recruitment.account.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "career-companion.verification")
public class VerificationProperties {

    private String secret = "";
    private boolean localCodeEcho;
    private String keyPrefix = "cc:verification";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret == null ? "" : secret;
    }

    public boolean isLocalCodeEcho() {
        return localCodeEcho;
    }

    public void setLocalCodeEcho(boolean localCodeEcho) {
        this.localCodeEcho = localCodeEcho;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }
}
