package com.careercompanion.recruitment.job.application;

public record EnterpriseJobStatsView(
        long total,
        long publishing,
        long draft,
        long offline,
        long pendingReview,
        long rejected
) {
}
