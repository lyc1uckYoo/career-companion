package com.careercompanion.recruitment.interview.domain;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.interview.domain.InterviewResponse.CONFIRMED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.DECLINED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.PENDING;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.CANCELLED;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.SCHEDULED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.STATE_SNAPSHOT_INVALID;

public record InterviewState(
        InterviewStatus status,
        InterviewResponse applicantResponse,
        long version,
        InterviewDetails details,
        Instant createdAt,
        Instant updatedAt,
        Instant terminalAt
) {

    public InterviewState {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(applicantResponse, "applicantResponse");
        Objects.requireNonNull(details, "details");
        createdAt = InterviewDetails.truncate(Objects.requireNonNull(
                createdAt,
                "createdAt"
        ));
        updatedAt = InterviewDetails.truncate(Objects.requireNonNull(
                updatedAt,
                "updatedAt"
        ));
        terminalAt = terminalAt == null
                ? null
                : InterviewDetails.truncate(terminalAt);

        boolean validStatusResponse = status == SCHEDULED
                ? applicantResponse == PENDING || applicantResponse == CONFIRMED
                : applicantResponse == PENDING
                || applicantResponse == CONFIRMED
                || (status == CANCELLED && applicantResponse == DECLINED);
        boolean validTerminal = status.terminal()
                ? terminalAt != null
                : terminalAt == null;
        boolean validTime = !updatedAt.isBefore(createdAt)
                && (terminalAt == null || !terminalAt.isBefore(createdAt));
        if (version < 0
                || !validStatusResponse
                || !validTerminal
                || !validTime) {
            throw new InterviewRuleException(STATE_SNAPSHOT_INVALID);
        }
    }
}
