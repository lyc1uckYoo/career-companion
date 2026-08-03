package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementCommands;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AdminAnnouncementCreateRequest
        extends AdminAnnouncementRequestSupport {

    @JsonAnySetter
    public void rejectUnknown(String ignoredName, Object ignoredValue) {
        markUnknownField();
    }

    public AdminAnnouncementCommands.Create toCommand() {
        return new AdminAnnouncementCommands.Create(requireContent());
    }
}
