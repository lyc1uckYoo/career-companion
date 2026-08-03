package com.careercompanion.recruitment.chat.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class ChatException extends ApiException {

    private ChatException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static ChatException validation() {
        return new ChatException(
                HttpStatus.BAD_REQUEST,
                "CHAT_VALIDATION_FAILED",
                "Chat request is invalid"
        );
    }

    public static ChatException forbidden() {
        return new ChatException(
                HttpStatus.FORBIDDEN,
                "CHAT_RELATIONSHIP_REQUIRED",
                "Chat is only available between related applicants and enterprises"
        );
    }

    public static ChatException notFound() {
        return new ChatException(
                HttpStatus.NOT_FOUND,
                "CHAT_MESSAGE_NOT_FOUND",
                "Chat message was not found"
        );
    }
}
