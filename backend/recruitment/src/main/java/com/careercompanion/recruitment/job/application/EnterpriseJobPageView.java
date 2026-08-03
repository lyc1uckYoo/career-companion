package com.careercompanion.recruitment.job.application;

import java.util.List;

public record EnterpriseJobPageView(
        List<EnterpriseJobSummaryView> items,
        int page,
        int size,
        long total
) {
    public EnterpriseJobPageView {
        items = List.copyOf(items);
    }
}
