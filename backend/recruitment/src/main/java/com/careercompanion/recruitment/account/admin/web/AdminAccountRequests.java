package com.careercompanion.recruitment.account.admin.web;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;

public final class AdminAccountRequests {

    private AdminAccountRequests() {
    }

    public record StatusUpdate(String status, Integer version) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record Create(
            String username,
            String password,
            String confirmPassword,
            String nickname,
            String roleCode,
            String phone,
            String email
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public static final class Update {
        private String nickname;
        private String roleCode;
        private String phone;
        private String email;
        private String newPassword;
        private String confirmPassword;
        private Integer version;
        private int present;

        @JsonSetter("nickname")
        public void setNickname(String value) {
            nickname = value;
            present |= 1;
        }

        @JsonSetter("roleCode")
        public void setRoleCode(String value) {
            roleCode = value;
            present |= 2;
        }

        @JsonSetter("phone")
        public void setPhone(String value) {
            phone = value;
            present |= 4;
        }

        @JsonSetter("email")
        public void setEmail(String value) {
            email = value;
            present |= 8;
        }

        @JsonSetter("newPassword")
        public void setNewPassword(String value) {
            newPassword = value;
            present |= 16;
        }

        @JsonSetter("confirmPassword")
        public void setConfirmPassword(String value) {
            confirmPassword = value;
            present |= 32;
        }

        @JsonSetter("version")
        public void setVersion(Integer value) {
            version = value;
            present |= 64;
        }

        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }

        public boolean allKeysPresent() {
            return present == 127;
        }

        public String nickname() { return nickname; }
        public String roleCode() { return roleCode; }
        public String phone() { return phone; }
        public String email() { return email; }
        public String newPassword() { return newPassword; }
        public String confirmPassword() { return confirmPassword; }
        public Integer version() { return version; }
    }
}
