package com.careercompanion.recruitment.notification.domain;

import org.junit.jupiter.api.Test;

import static com.careercompanion.recruitment.notification.domain.NotificationRecipientType.USER;
import static com.careercompanion.recruitment.notification.domain.NotificationSourceType.APPLICATION_EVENT;
import static com.careercompanion.recruitment.notification.domain.NotificationSourceType.INTERVIEW_EVENT;
import static com.careercompanion.recruitment.notification.domain.NotificationType.INTERVIEW_SCHEDULED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationDedupeKeyTest {

    @Test
    void generatesContractCanonicalTextAndLowercaseSha256() {
        NotificationDedupeKey key = NotificationDedupeKey.create(
                USER,
                1013,
                INTERVIEW_SCHEDULED,
                INTERVIEW_EVENT,
                52001,
                0
        );

        assertThat(key.canonicalText()).isEqualTo(
                "USER:1013:INTERVIEW_SCHEDULED:INTERVIEW_EVENT:52001:0"
        );
        assertThat(key.sha256()).isEqualTo(
                "3f95d6bcebe083bffb101e942b464d8c"
                        + "a237171bcbab54550cc3d5c6b40f1815"
        );
        assertThat(key.sha256()).matches("[0-9a-f]{64}");
    }

    @Test
    void rejectsInvalidIdsVersionsAndTypeSourcePairs() {
        assertThatThrownBy(() -> NotificationDedupeKey.create(
                USER,
                0,
                INTERVIEW_SCHEDULED,
                INTERVIEW_EVENT,
                52001,
                0
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationDedupeKey.create(
                USER,
                1013,
                INTERVIEW_SCHEDULED,
                INTERVIEW_EVENT,
                52001,
                -1
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationDedupeKey.create(
                USER,
                1013,
                INTERVIEW_SCHEDULED,
                APPLICATION_EVENT,
                52001,
                0
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
