package com.careercompanion.recruitment.auth.web;

import java.util.List;

public record PermissionResponse(List<String> permissions) {

    public PermissionResponse {
        permissions = List.copyOf(permissions);
    }
}
