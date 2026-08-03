package com.careercompanion.recruitment.chat.web;

import com.careercompanion.framework.auth.PrincipalType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ChatRequests {

    private ChatRequests() {
    }

    public record Send(
            @NotBlank @Size(min = 8, max = 64) String clientMessageId,
            @NotNull PrincipalType receiverType,
            long receiverId,
            @NotBlank @Size(max = 2000) String content
    ) {
    }
}
