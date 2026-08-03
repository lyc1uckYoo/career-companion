package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.recruitment.notification.domain.AnnouncementContent;

public final class AdminAnnouncementCommands {

    private AdminAnnouncementCommands() {
    }

    public record Create(AnnouncementContent content) {
        public Create {
            if (content == null) {
                throw AdminAnnouncementException.validationFailed();
            }
        }
    }

    public record Update(
            AnnouncementContent content,
            long version
    ) {
        public Update {
            if (content == null || version < 0) {
                throw AdminAnnouncementException.validationFailed();
            }
        }
    }

    public record Publish(long version) {
        public Publish {
            if (version < 0) {
                throw AdminAnnouncementException.validationFailed();
            }
        }
    }

    public record Withdraw(
            long version,
            String reason
    ) {
        public Withdraw {
            reason = normalizeReason(reason);
            if (version < 0) {
                throw AdminAnnouncementException.validationFailed();
            }
        }

        private static String normalizeReason(String value) {
            if (value == null) {
                throw AdminAnnouncementException.withdrawReasonRequired();
            }
            String normalized = value.trim();
            int length = normalized.codePointCount(0, normalized.length());
            if (length < 2 || length > 500) {
                throw AdminAnnouncementException.withdrawReasonRequired();
            }
            return normalized;
        }
    }
}
