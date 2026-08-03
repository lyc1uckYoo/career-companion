package com.careercompanion.recruitment.applicationplan.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class ApplicationPlanException extends ApiException {
    private ApplicationPlanException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static ApplicationPlanException validation() {
        return new ApplicationPlanException(
                HttpStatus.BAD_REQUEST,
                "APPLICATION_PLAN_VALIDATION_FAILED",
                "Application plan request is invalid");
    }

    public static ApplicationPlanException notFound() {
        return new ApplicationPlanException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_PLAN_NOT_FOUND",
                "Application plan was not found");
    }

    public static ApplicationPlanException targetNotFound() {
        return new ApplicationPlanException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_PLAN_TARGET_NOT_FOUND",
                "Linked job or resume was not found");
    }

    public static ApplicationPlanException duplicate() {
        return new ApplicationPlanException(
                HttpStatus.CONFLICT,
                "APPLICATION_PLAN_ALREADY_EXISTS",
                "This job is already tracked");
    }

    public static ApplicationPlanException versionConflict() {
        return new ApplicationPlanException(
                HttpStatus.CONFLICT,
                "APPLICATION_PLAN_VERSION_CONFLICT",
                "Application plan version is stale");
    }
}
