package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementCommands;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AdminAnnouncementPublishRequest {

    private Long version;
    private boolean unknownField;

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    @JsonAnySetter
    public void rejectUnknown(String ignoredName, Object ignoredValue) {
        unknownField = true;
    }

    public AdminAnnouncementCommands.Publish toCommand() {
        if (unknownField || version == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        return new AdminAnnouncementCommands.Publish(version);
    }
}
