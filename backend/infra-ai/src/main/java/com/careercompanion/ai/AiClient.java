package com.careercompanion.ai;

import java.util.List;

public interface AiClient {

    String generate(AiCallConfig config, String prompt);

    AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    );

    default List<AiToolSelection> selectTools(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    ) {
        AiToolSelection selection = selectTool(
                config,
                messages,
                tools,
                cancellation
        );
        return selection == null ? List.of() : List.of(selection);
    }

    default AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            String requiredToolName,
            int maxTokens,
            AiStreamCancellation cancellation
    ) {
        return selectTool(
                config,
                messages,
                tools,
                cancellation
        );
    }

    void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            boolean deepThinking,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    );

    default void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            AiStreamOptions options,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) {
        stream(
                config,
                messages,
                options.thinkingMode() != AiThinkingMode.DISABLED,
                cancellation,
                listener
        );
    }
}
