package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementCommands;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AdminAnnouncementWithdrawRequest {

    private Long version;
    private String reason;
    private boolean unknownField;

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    @JsonAnySetter
    public void rejectUnknown(String ignoredName, Object ignoredValue) {
        unknownField = true;
    }

    public AdminAnnouncementCommands.Withdraw toCommand() {
        AdminAnnouncementCommands.Withdraw command =
                new AdminAnnouncementCommands.Withdraw(
                        version == null ? -1 : version,
                        reason
                );
        if (unknownField) {
            throw AdminAnnouncementException.validationFailed();
        }
        return command;
    }
}
