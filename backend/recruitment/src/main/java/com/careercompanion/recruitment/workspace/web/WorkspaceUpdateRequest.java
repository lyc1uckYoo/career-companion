package com.careercompanion.recruitment.workspace.web;

import com.careercompanion.recruitment.workspace.application.WorkspaceException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.time.Instant;

public final class WorkspaceUpdateRequest {

    private String remark;
    private Instant reminderAt;
    private Integer version;
    private boolean remarkPresent;
    private boolean reminderAtPresent;

    @JsonSetter("remark")
    public void setRemark(String remark) {
        this.remark = remark;
        this.remarkPresent = true;
    }

    @JsonSetter("reminderAt")
    public void setReminderAt(Instant reminderAt) {
        this.reminderAt = reminderAt;
        this.reminderAtPresent = true;
    }

    @JsonSetter("version")
    public void setVersion(Integer version) {
        this.version = version;
    }

    public String remark() {
        return remark;
    }

    public Instant reminderAt() {
        return reminderAt;
    }

    public Integer version() {
        return version;
    }

    public boolean remarkPresent() {
        return remarkPresent;
    }

    public boolean reminderAtPresent() {
        return reminderAtPresent;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw WorkspaceException.validation();
    }
}
