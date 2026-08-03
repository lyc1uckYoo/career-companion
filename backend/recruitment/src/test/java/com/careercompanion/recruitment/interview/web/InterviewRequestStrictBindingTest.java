package com.careercompanion.recruitment.interview.web;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterviewRequestStrictBindingTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @Test
    void rejectsUnknownFieldsEvenWhenGlobalMapperIgnoresThem() {
        assertThatThrownBy(() -> mapper.readValue(
                """
                {
                  "scheduledStartAt":"2026-07-29T10:00:00+08:00",
                  "method":"ONLINE",
                  "locationDetails":"meeting",
                  "reason":"must-not-be-ignored"
                }
                """,
                InterviewScheduleRequest.class
        )).hasMessageContaining("Unknown interview field");
    }

    @Test
    void remembersReasonPresenceForStatusSpecificShapes() throws Exception {
        InterviewTransitionRequest withoutReason = mapper.readValue(
                """
                {"targetStatus":"COMPLETED","version":1}
                """,
                InterviewTransitionRequest.class
        );
        InterviewTransitionRequest nullReason = mapper.readValue(
                """
                {"targetStatus":"COMPLETED","version":1,"reason":null}
                """,
                InterviewTransitionRequest.class
        );

        assertThat(withoutReason.reasonPresent()).isFalse();
        assertThat(nullReason.reasonPresent()).isTrue();
    }
}
