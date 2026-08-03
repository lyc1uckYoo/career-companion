package com.careercompanion.recruitment.interview.domain;

public record InterviewTransition(
        InterviewState before,
        InterviewState after,
        InterviewAction action,
        InterviewActorType actorType,
        String reason
) {
}
