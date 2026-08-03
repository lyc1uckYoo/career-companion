package com.careercompanion.recruitment.job.domain;

public record JobTransition(
        JobState before,
        JobState after,
        JobEventType eventType,
        String reason
) {

    public boolean changed() {
        return eventType != null;
    }

    public static JobTransition unchanged(JobState state) {
        return new JobTransition(state, state, null, null);
    }
}
