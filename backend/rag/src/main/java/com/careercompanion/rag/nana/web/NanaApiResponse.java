package com.careercompanion.rag.nana.web;

public record NanaApiResponse<T>(
        String code,
        String message,
        T data,
        String traceId
) {
    public static <T> NanaApiResponse<T> success(
            T data,
            String traceId
    ) {
        return new NanaApiResponse<>("OK", "Success", data, traceId);
    }
}
