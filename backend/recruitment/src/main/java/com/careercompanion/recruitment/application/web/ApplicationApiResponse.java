package com.careercompanion.recruitment.application.web;

public record ApplicationApiResponse<T>(
        String code,
        String message,
        T data,
        String traceId
) {
    public static <T> ApplicationApiResponse<T> success(
            T data,
            String traceId
    ) {
        return new ApplicationApiResponse<>(
                "OK",
                "Success",
                data,
                traceId
        );
    }
}
