package com.careercompanion.recruitment.resume.persistence;

import com.careercompanion.recruitment.resume.application.ResumeContentCommand;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;

public final class ResumeInsertRow {

    private Long id;
    private final long applicantId;
    private final ResumeContentCommand content;

    public ResumeInsertRow(long applicantId, ResumeContentCommand content) {
        this.applicantId = applicantId;
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public long getApplicantId() {
        return applicantId;
    }

    public String getTitle() {
        return content.title();
    }

    public String getDescription() {
        return content.description();
    }

    public ResumeStatus getStatus() {
        return ResumeStatus.DRAFT;
    }

    public ResumeTemplateCode getTemplateCode() {
        return content.templateCode();
    }

    public String getName() {
        return content.name();
    }

    public String getPhone() {
        return content.phone();
    }

    public String getEmail() {
        return content.email();
    }

    public String getTargetPosition() {
        return content.targetPosition();
    }

    public String getAvatarUrl() {
        return content.avatarUrl();
    }

    public int getCompleteness() {
        return content.completeness();
    }
}
