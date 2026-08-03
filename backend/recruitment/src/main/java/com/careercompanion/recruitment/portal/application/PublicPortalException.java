package com.careercompanion.recruitment.portal.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class PublicPortalException extends ApiException {
    private PublicPortalException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static PublicPortalException validation() {
        return new PublicPortalException(HttpStatus.BAD_REQUEST,
                "PUBLIC_PORTAL_VALIDATION_FAILED", "Public portal query is invalid");
    }

    public static PublicPortalException companyNotFound() {
        return new PublicPortalException(HttpStatus.NOT_FOUND,
                "PUBLIC_COMPANY_NOT_FOUND", "Company was not found");
    }

    public static PublicPortalException targetNotFound() {
        return new PublicPortalException(HttpStatus.NOT_FOUND,
                "COLLECTION_TARGET_NOT_FOUND", "Collection target was not found");
    }
}
