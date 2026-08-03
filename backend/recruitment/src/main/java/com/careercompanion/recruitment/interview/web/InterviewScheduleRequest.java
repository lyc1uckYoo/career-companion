package com.careercompanion.recruitment.interview.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;

public record InterviewScheduleRequest(
        String scheduledStartAt,
        Integer durationMinutes,
        InterviewMethod method,
        String locationDetails,
        String enterpriseNote
) {

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown interview field");
    }
}
