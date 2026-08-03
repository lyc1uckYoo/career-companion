package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;

public record AdminAnnouncementDeleteRequest(Long version) {
    public long requireVersion() {
        if (version == null || version < 0) {
            throw AdminAnnouncementException.validationFailed();
        }
        return version;
    }
}
