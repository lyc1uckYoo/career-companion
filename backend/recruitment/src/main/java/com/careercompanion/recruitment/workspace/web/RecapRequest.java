package com.careercompanion.recruitment.workspace.web;

import com.careercompanion.recruitment.workspace.application.WorkspaceException;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public record RecapRequest(
        String outcome,
        Integer version
) {

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw WorkspaceException.validation();
    }
}
