package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;

import java.util.List;

public interface NanaTool {

    String name();

    default NanaToolTransport transport() {
        return NanaToolTransport.LOCAL;
    }

    default boolean availableTo(AuthenticatedPrincipal principal) {
        return principal != null;
    }

    default NanaToolExecutionPolicy executionPolicy() {
        return NanaToolExecutionPolicy.readOnly();
    }

    String plannerInstruction();

    String inputSchema();

    String callSummary();

    default String resultAnalysis(NanaToolResult result) {
        return result.summary();
    }

    default String modelInstruction() {
        return "只基于本轮工具结果回答，不得补造工具没有返回的事实。";
    }

    default String directAnswer(NanaToolResult result) {
        return null;
    }

    default List<NanaToolSuggestion> openingSuggestions(
            AuthenticatedPrincipal principal
    ) {
        return List.of();
    }

    default List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            NanaToolResult result
    ) {
        return List.of();
    }

    NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    );
}
