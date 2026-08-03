package com.careercompanion.recruitment.job.web;

import com.careercompanion.recruitment.job.application.EnterpriseJobException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.time.Instant;

public final class EnterpriseJobRepublishRequest {

    private Long version;
    private Instant expiresAt;
    private boolean expiresAtPresent;

    public EnterpriseJobRepublishRequest() {
    }

    @JsonSetter("version")
    public void setVersion(Long version) {
        this.version = version;
    }

    @JsonSetter("expiresAt")
    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
        this.expiresAtPresent = true;
    }

    public long requireVersion() {
        if (version == null || version < 0) {
            throw EnterpriseJobException.validationFailed();
        }
        return version;
    }

    public Instant requireExplicitExpiresAt() {
        if (!expiresAtPresent) {
            throw EnterpriseJobException.validationFailed();
        }
        return expiresAt;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw EnterpriseJobException.validationFailed();
    }
}
