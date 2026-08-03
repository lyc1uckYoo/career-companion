package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.job.domain.JobContent;
import com.careercompanion.recruitment.job.domain.JobState;

import java.time.Instant;

public final class EnterpriseJobInsertRow {

    private Long id;
    private final long companyId;
    private final JobContent content;
    private final JobState state;
    private final Instant expiresAt;

    public EnterpriseJobInsertRow(
            long companyId,
            JobContent content,
            JobState state,
            Instant expiresAt
    ) {
        this.companyId = companyId;
        this.content = content;
        this.state = state;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public long getCompanyId() {
        return companyId;
    }

    public JobContent getContent() {
        return content;
    }

    public JobState getState() {
        return state;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
