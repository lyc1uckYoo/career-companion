package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminAnnouncementRequestTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rejectsUnknownCreateFieldWithoutIgnoringIt() throws Exception {
        AdminAnnouncementCreateRequest request = objectMapper.readValue(
                """
                {
                  "title":"系统公告",
                  "content":"正文内容",
                  "audienceType":"ALL",
                  "unexpected":true
                }
                """,
                AdminAnnouncementCreateRequest.class
        );

        assertThatThrownBy(request::toCommand)
                .isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_VALIDATION_FAILED");
    }

    @Test
    void prioritizesInvalidWithdrawReasonOverUnknownAndMissingVersion()
            throws Exception {
        AdminAnnouncementWithdrawRequest request = objectMapper.readValue(
                """
                {"reason":"x","unexpected":true}
                """,
                AdminAnnouncementWithdrawRequest.class
        );

        assertThatThrownBy(request::toCommand)
                .isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_WITHDRAW_REASON_REQUIRED");
    }

    @Test
    void normalizesValidWithdrawReason() throws Exception {
        AdminAnnouncementWithdrawRequest request = objectMapper.readValue(
                """
                {"version":3,"reason":"  内容已过期  "}
                """,
                AdminAnnouncementWithdrawRequest.class
        );

        assertThat(request.toCommand().reason()).isEqualTo("内容已过期");
    }

    @Test
    void rejectsUnknownUpdateAndPublishFields() throws Exception {
        AdminAnnouncementUpdateRequest update = objectMapper.readValue(
                """
                {
                  "title":"系统公告",
                  "content":"正文内容",
                  "audienceType":"ALL",
                  "version":0,
                  "unexpected":true
                }
                """,
                AdminAnnouncementUpdateRequest.class
        );
        AdminAnnouncementPublishRequest publish = objectMapper.readValue(
                """
                {"version":0,"unexpected":true}
                """,
                AdminAnnouncementPublishRequest.class
        );

        assertThatThrownBy(update::toCommand)
                .isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_VALIDATION_FAILED");
        assertThatThrownBy(publish::toCommand)
                .isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_VALIDATION_FAILED");
    }
}
