package com.careercompanion.recruitment.enterprise.admin.web;

import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewDecisionCommand;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public record AdminEnterpriseReviewDecisionRequest(
        String decision,
        String reason,
        Long profileVersion
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException(
                "Unknown admin enterprise review field: " + fieldName
        );
    }

    public AdminEnterpriseReviewDecisionCommand toCommand() {
        return AdminEnterpriseReviewDecisionCommand.parse(
                decision,
                reason,
                profileVersion
        );
    }
}
