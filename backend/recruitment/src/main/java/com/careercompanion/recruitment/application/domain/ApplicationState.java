package com.careercompanion.recruitment.application.domain;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.application.domain.ApplicationViolation.STATE_SNAPSHOT_INVALID;

public record ApplicationState(
        ApplicationStatus status,
        long version,
        Instant submittedAt,
        Instant updatedAt,
        Instant terminalAt
) {

    public ApplicationState {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(submittedAt, "submittedAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        boolean invalidTime = updatedAt.isBefore(submittedAt)
                || (terminalAt != null && !terminalAt.equals(updatedAt));
        boolean invalidTerminal = status.terminal()
                ? terminalAt == null
                : terminalAt != null;
        if (version < 0 || invalidTime || invalidTerminal) {
            throw new ApplicationRuleException(STATE_SNAPSHOT_INVALID);
        }
    }
}
