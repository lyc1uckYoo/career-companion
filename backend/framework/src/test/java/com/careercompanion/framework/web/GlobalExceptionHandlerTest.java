package com.careercompanion.framework.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void preservesAuthenticationValidationCode() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST",
                "/api/auth/login"
        );

        ApiErrorResponse body = handler.handleValidation(
                invalidMessage(),
                request
        ).getBody();

        assertThat(body).isNotNull();
        assertThat(body.code()).isEqualTo("AUTH_REQUEST_INVALID");
    }

    @Test
    void usesGenericValidationCodeOutsideAuthentication() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "PUT",
                "/api/applicant/profile"
        );

        ApiErrorResponse body = handler.handleValidation(
                invalidMessage(),
                request
        ).getBody();

        assertThat(body).isNotNull();
        assertThat(body.code()).isEqualTo("VALIDATION_FAILED");
    }

    private HttpMessageNotReadableException invalidMessage() {
        return new HttpMessageNotReadableException(
                "invalid",
                new MockHttpInputMessage(new byte[0])
        );
    }
}
