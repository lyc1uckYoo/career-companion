package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;

import java.time.Instant;
import java.util.List;

public final class EnterpriseApplicationViews {

    private EnterpriseApplicationViews() {
    }

    public record Summary(
            long id,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            ApplicationStatus status,
            long version,
            String applicantName,
            String email,
            String targetPosition,
            int completeness,
            Instant submittedAt,
            Instant updatedAt,
            Instant terminalAt
    ) {
    }

    public record Page(
            List<Summary> items,
            int page,
            int size,
            long total
    ) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record Stats(
            long pendingCount,
            long todayNewCount,
            long interviewingCount,
            long offerCount
    ) {
    }

    public record Event(
            long id,
            ApplicationAction action,
            ApplicationStatus beforeStatus,
            ApplicationStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            ApplicationActorType actorType,
            String reason,
            Instant occurredAt
    ) {
    }

    public record Education(
            long id,
            String schoolName,
            String majorName,
            String degree,
            String startMonth,
            String endMonth,
            boolean current,
            String description,
            int sortOrder
    ) {
    }

    public record Experience(
            long id,
            String companyName,
            String position,
            String employmentType,
            String startMonth,
            String endMonth,
            boolean current,
            String description,
            int sortOrder
    ) {
    }

    public record Skill(
            long id,
            String name,
            int sortOrder
    ) {
    }

    public record ResumeSnapshot(
            int schemaVersion,
            String title,
            String description,
            String templateCode,
            String name,
            String phone,
            String email,
            String targetPosition,
            String avatarUrl,
            int completeness,
            List<Education> education,
            List<Experience> experiences,
            List<Skill> skills,
            String contentHash,
            Instant createdAt
    ) {
        public ResumeSnapshot {
            education = List.copyOf(education);
            experiences = List.copyOf(experiences);
            skills = List.copyOf(skills);
        }
    }

    public record Detail(
            long id,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            ApplicationStatus status,
            long version,
            Instant submittedAt,
            Instant updatedAt,
            Instant terminalAt,
            ResumeSnapshot resumeSnapshot,
            List<Event> timeline
    ) {
        public Detail {
            timeline = List.copyOf(timeline);
        }
    }
}
