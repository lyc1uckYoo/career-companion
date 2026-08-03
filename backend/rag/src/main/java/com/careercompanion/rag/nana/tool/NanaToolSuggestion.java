package com.careercompanion.rag.nana.tool;

public record NanaToolSuggestion(
        String id,
        String label,
        String description,
        Action action,
        String prompt,
        String route
) {

    public enum Action {
        SEND_MESSAGE,
        NAVIGATE
    }

    public static NanaToolSuggestion prompt(
            String id,
            String label,
            String description,
            String prompt
    ) {
        return new NanaToolSuggestion(
                id,
                label,
                description,
                Action.SEND_MESSAGE,
                prompt,
                null
        );
    }

    public static NanaToolSuggestion route(
            String id,
            String label,
            String description,
            String route
    ) {
        return new NanaToolSuggestion(
                id,
                label,
                description,
                Action.NAVIGATE,
                null,
                route
        );
    }
}
