package com.careercompanion.recruitment.job.web;

public record JobApiResponse<T>(
        String code,
        String message,
        T data,
        String traceId
) {
    public static <T> JobApiResponse<T> success(T data, String traceId) {
        return new JobApiResponse<>("OK", "Success", data, traceId);
    }
}
