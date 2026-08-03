package com.careercompanion.recruitment.community.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class CommunityException extends ApiException {

    private CommunityException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static CommunityException validation() {
        return new CommunityException(
                HttpStatus.BAD_REQUEST,
                "COMMUNITY_VALIDATION_FAILED",
                "Community request is invalid"
        );
    }

    public static CommunityException notFound() {
        return new CommunityException(
                HttpStatus.NOT_FOUND,
                "COMMUNITY_POST_NOT_FOUND",
                "Community post was not found"
        );
    }

    public static CommunityException forbidden() {
        return new CommunityException(
                HttpStatus.FORBIDDEN,
                "COMMUNITY_POST_FORBIDDEN",
                "Community post does not belong to the current user"
        );
    }
}
