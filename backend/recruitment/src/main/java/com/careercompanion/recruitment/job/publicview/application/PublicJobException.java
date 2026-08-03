package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class PublicJobException extends ApiException {

    private PublicJobException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static PublicJobException validationFailed() {
        return new PublicJobException(
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED",
                "Public job query is invalid"
        );
    }

    public static PublicJobException notFound() {
        return new PublicJobException(
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND",
                "Job was not found"
        );
    }
}
