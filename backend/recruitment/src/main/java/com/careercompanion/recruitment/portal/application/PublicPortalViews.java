package com.careercompanion.recruitment.portal.application;

import com.careercompanion.recruitment.job.publicview.application.PublicJobSummaryView;
import java.time.Instant;
import java.util.List;

public final class PublicPortalViews {
    private PublicPortalViews() {
    }

    public record CompanySummary(
            long id, String name, String logoUrl, String industry, String city,
            Integer scaleCode, String description, long openJobCount, long followCount
    ) {
    }

    public record CompanyDetail(
            long id, String name, String logoUrl, String industry, String city,
            Integer scaleCode, String description, long openJobCount, long followCount,
            String address, String websiteUrl, String recruitmentUrl
    ) {
    }

    public record School(int id, String name, String type, String location) {
    }

    public record Major(int id, String name) {
    }

    public record MajorGroup(String label, List<Major> options) {
        public MajorGroup {
            options = List.copyOf(options);
        }
    }

    public record Testimonial(long id, String avatar, String name, String title, String text) {
    }

    public record Stats(long jobCount, long companyCount, long applicantCount, long successCaseCount) {
    }

    public record Count(String name, long count) {
    }

    public record JobOption(long id, String title, long companyId, String companyName) {
    }

    public record Page<T>(List<T> items, int page, int size, long total) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record RelationStatus(long targetId, boolean active, Instant updatedAt) {
    }

    public record CollectedJob(PublicJobSummaryView job, Instant collectedAt) {
    }

    public record FollowedCompany(
            CompanySummary company, Instant followedAt, boolean hasNewJob) {
    }
}
