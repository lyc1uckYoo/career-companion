package com.careercompanion.recruitment.enterprise.admin.application;

import java.util.List;

public record AdminEnterpriseReviewPageView(
        List<AdminEnterpriseReviewSummaryView> items,
        int page,
        int size,
        long total
) {

    public AdminEnterpriseReviewPageView {
        items = List.copyOf(items);
    }
}
