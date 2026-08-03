package com.careercompanion.recruitment.job.admin.web;

import com.careercompanion.recruitment.job.admin.application.AdminJobReviewDecisionCommand;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AdminJobReviewDecisionRequest {

    private String decision;
    private String reason;
    private Long version;
    private Long submittedContentVersion;
    private boolean unknownField;

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Long getSubmittedContentVersion() {
        return submittedContentVersion;
    }

    public void setSubmittedContentVersion(Long submittedContentVersion) {
        this.submittedContentVersion = submittedContentVersion;
    }

    @JsonAnySetter
    public void rejectUnknown(String ignoredName, Object ignoredValue) {
        unknownField = true;
    }

    public AdminJobReviewDecisionCommand toCommand() {
        if (unknownField) {
            throw AdminJobReviewException.validationFailed();
        }
        return AdminJobReviewDecisionCommand.parse(
                decision,
                reason,
                version,
                submittedContentVersion
        );
    }
}
