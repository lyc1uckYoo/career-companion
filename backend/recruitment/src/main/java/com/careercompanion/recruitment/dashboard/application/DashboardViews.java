package com.careercompanion.recruitment.dashboard.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class DashboardViews {

    private DashboardViews() {
    }

    public record Enterprise(
            long activeJobs,
            long totalApplications,
            long pendingApplications,
            long monthlyInterviews,
            BigDecimal publishRate,
            BigDecimal applicationProcessRate,
            BigDecimal interviewCompletionRate,
            BigDecimal offerRate,
            Instant asOf
    ) {
    }

    public record Admin(
            long totalUsers,
            long totalResumes,
            long totalJobs,
            long totalEnterprises,
            Trend trend,
            List<Distribution> distribution
    ) {
        public Admin {
            distribution = List.copyOf(distribution);
        }
    }

    public record Trend(String granularity, List<TrendPoint> points) {
        public Trend {
            points = List.copyOf(points);
        }
    }

    public record TrendPoint(
            String period,
            long newUsers,
            long newJobs,
            long newEnterprises
    ) {
    }

    public record Distribution(String type, long value) {
    }
}
