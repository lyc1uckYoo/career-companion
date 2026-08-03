package com.careercompanion.framework.web;

import java.util.Map;

public record ApiErrorResponse(
        String code,
        String message,
        String traceId,
        Map<String, Object> details
) {
    public ApiErrorResponse {
        details = Map.copyOf(details);
    }
}
