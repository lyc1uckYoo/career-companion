package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementCommands;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AdminAnnouncementUpdateRequest
        extends AdminAnnouncementRequestSupport {

    private Long version;

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    @JsonAnySetter
    public void rejectUnknown(String ignoredName, Object ignoredValue) {
        markUnknownField();
    }

    public AdminAnnouncementCommands.Update toCommand() {
        if (version == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        return new AdminAnnouncementCommands.Update(
                requireContent(),
                version
        );
    }
}
