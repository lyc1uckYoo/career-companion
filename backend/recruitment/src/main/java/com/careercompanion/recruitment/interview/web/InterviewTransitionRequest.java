package com.careercompanion.recruitment.interview.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.careercompanion.recruitment.interview.application.InterviewException;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;

public final class InterviewTransitionRequest {

    private InterviewStatus targetStatus;
    private Long version;
    private String reason;
    private boolean reasonPresent;

    public InterviewStatus targetStatus() {
        return targetStatus;
    }

    @JsonProperty
    public void setTargetStatus(InterviewStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public long requiredVersion() {
        if (version == null) {
            throw InterviewException.validationFailed();
        }
        return version;
    }

    @JsonProperty
    public void setVersion(Long version) {
        this.version = version;
    }

    public String reason() {
        return reason;
    }

    public boolean reasonPresent() {
        return reasonPresent;
    }

    @JsonProperty
    public void setReason(String reason) {
        this.reason = reason;
        this.reasonPresent = true;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown interview field");
    }
}
