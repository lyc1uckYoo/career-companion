package com.careercompanion.rag.nana.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NanaChatRequest(
        @NotBlank
        @Size(max = 4000)
        String message,

        @Pattern(regexp =
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-"
                        + "[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        String conversationId,

        Boolean deepThinking
) {
}
