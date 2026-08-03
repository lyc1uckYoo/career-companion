package com.careercompanion.recruitment.applicationplan.web;

import java.time.Instant;

public final class ApplicationPlanRequests {
    private ApplicationPlanRequests() {
    }

    public record Create(
            Long jobId,
            Long resumeId,
            String companyName,
            String positionTitle,
            String status,
            String remark,
            Instant reminderAt) {
    }

    public record Update(
            Long resumeId,
            String companyName,
            String positionTitle,
            String status,
            String remark,
            Instant reminderAt,
            Integer version) {
    }

    public record Status(String status, Integer version) {
    }
}
