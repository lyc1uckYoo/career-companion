package com.careercompanion.recruitment.interview.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.careercompanion.recruitment.interview.application.InterviewException;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;

public record InterviewRescheduleRequest(
        Long version,
        String scheduledStartAt,
        Integer durationMinutes,
        InterviewMethod method,
        String locationDetails,
        String enterpriseNote
) {

    public long requiredVersion() {
        if (version == null) {
            throw InterviewException.validationFailed();
        }
        return version;
    }

    public int requiredDurationMinutes() {
        if (durationMinutes == null) {
            throw InterviewException.validationFailed();
        }
        return durationMinutes;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown interview field");
    }
}
