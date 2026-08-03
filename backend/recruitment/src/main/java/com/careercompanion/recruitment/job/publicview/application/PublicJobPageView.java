package com.careercompanion.recruitment.job.publicview.application;

import java.util.List;

public record PublicJobPageView(
        List<PublicJobSummaryView> items,
        int page,
        int size,
        long total
) {
    public PublicJobPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
