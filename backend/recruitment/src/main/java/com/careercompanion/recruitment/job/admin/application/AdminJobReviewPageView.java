package com.careercompanion.recruitment.job.admin.application;

import java.util.List;

public record AdminJobReviewPageView(
        List<AdminJobReviewSummaryView> items,
        int page,
        int size,
        long total
) {
    public AdminJobReviewPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
