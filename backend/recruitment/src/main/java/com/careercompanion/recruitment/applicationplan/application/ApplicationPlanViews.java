package com.careercompanion.recruitment.applicationplan.application;

import java.time.Instant;
import java.util.List;

public final class ApplicationPlanViews {
    private ApplicationPlanViews() {
    }

    public record Detail(
            long id,
            Long companyId,
            Long jobId,
            Long resumeId,
            String companyName,
            String positionTitle,
            String status,
            String remark,
            Instant reminderAt,
            int version,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record Page(List<Detail> items, int page, int size, long total) {
    }
}
