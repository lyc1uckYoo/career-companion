package com.careercompanion.recruitment.resume.domain;

import java.util.EnumSet;
import java.util.Set;

public enum ResumeStatus {
    DRAFT,
    ACTIVE,
    ARCHIVED;

    public boolean canTransitionTo(ResumeStatus target) {
        if (target == null || target == this) {
            return false;
        }
        Set<ResumeStatus> allowed = switch (this) {
            case DRAFT -> EnumSet.of(ACTIVE, ARCHIVED);
            case ACTIVE -> EnumSet.of(DRAFT, ARCHIVED);
            case ARCHIVED -> EnumSet.of(DRAFT);
        };
        return allowed.contains(target);
    }
}
