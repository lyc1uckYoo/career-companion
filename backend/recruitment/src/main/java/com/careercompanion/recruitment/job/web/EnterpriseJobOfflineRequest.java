package com.careercompanion.recruitment.job.web;

import com.careercompanion.recruitment.job.application.EnterpriseJobException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public record EnterpriseJobOfflineRequest(Long version, String reason) {
    public long requireVersion() {
        if (version == null || version < 0) {
            throw EnterpriseJobException.validationFailed();
        }
        return version;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw EnterpriseJobException.validationFailed();
    }
}
