package com.careercompanion.recruitment.application.domain;

public record ApplicationTransition(
        ApplicationState before,
        ApplicationState after,
        ApplicationAction action,
        ApplicationActorType actorType,
        String reason
) {
}
