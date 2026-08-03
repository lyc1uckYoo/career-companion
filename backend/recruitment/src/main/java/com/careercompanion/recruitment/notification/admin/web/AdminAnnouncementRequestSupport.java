package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType;
import com.careercompanion.recruitment.notification.domain.AnnouncementContent;
import com.careercompanion.recruitment.notification.domain.AnnouncementRuleException;

import java.util.Locale;

abstract class AdminAnnouncementRequestSupport {

    private String title;
    private String content;
    private String audienceType;
    private Long targetPrincipalId;
    private boolean unknownField;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getAudienceType() {
        return audienceType;
    }

    public void setAudienceType(String audienceType) {
        this.audienceType = audienceType;
    }

    public Long getTargetPrincipalId() {
        return targetPrincipalId;
    }

    public void setTargetPrincipalId(Long targetPrincipalId) {
        this.targetPrincipalId = targetPrincipalId;
    }

    protected void markUnknownField() {
        unknownField = true;
    }

    protected AnnouncementContent requireContent() {
        if (unknownField) {
            throw AdminAnnouncementException.validationFailed();
        }
        try {
            return new AnnouncementContent(
                    title,
                    content,
                    parseAudienceType(audienceType),
                    targetPrincipalId
            );
        } catch (AnnouncementRuleException
                | NullPointerException
                | IllegalArgumentException exception) {
            throw AdminAnnouncementException.validationFailed();
        }
    }

    private AnnouncementAudienceType parseAudienceType(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw AdminAnnouncementException.validationFailed();
        }
        try {
            return AnnouncementAudienceType.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw AdminAnnouncementException.validationFailed();
        }
    }
}
