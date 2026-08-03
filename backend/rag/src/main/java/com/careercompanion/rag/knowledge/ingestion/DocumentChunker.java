package com.careercompanion.rag.knowledge.ingestion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DocumentChunker {

    private final int targetCharacters;
    private final int overlapCharacters;

    public DocumentChunker(
            @Value("${career-companion.rag.chunk-size:1000}") int targetCharacters,
            @Value("${career-companion.rag.chunk-overlap:150}") int overlapCharacters
    ) {
        if (targetCharacters < 200 || overlapCharacters < 0
                || overlapCharacters >= targetCharacters) {
            throw new IllegalArgumentException("Invalid RAG chunk configuration");
        }
        this.targetCharacters = targetCharacters;
        this.overlapCharacters = overlapCharacters;
    }

    public List<String> chunk(String text) {
        String cleaned = TextCleaner.clean(text);
        if (cleaned.isBlank()) {
            return List.of();
        }
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < cleaned.length()) {
            int hardEnd = Math.min(cleaned.length(), start + targetCharacters);
            int end = boundary(cleaned, start, hardEnd);
            String chunk = cleaned.substring(start, end).trim();
            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }
            if (end >= cleaned.length()) {
                break;
            }
            int next = Math.max(start + 1, end - overlapCharacters);
            int newline = cleaned.indexOf('\n', next);
            start = newline >= 0 && newline < end ? newline + 1 : next;
        }
        return List.copyOf(chunks);
    }

    private int boundary(String text, int start, int hardEnd) {
        if (hardEnd == text.length()) {
            return hardEnd;
        }
        int minimum = start + targetCharacters / 2;
        for (int cursor = hardEnd; cursor >= minimum; cursor--) {
            char previous = text.charAt(cursor - 1);
            if (previous == '\n' || previous == '。' || previous == '！'
                    || previous == '？' || previous == '.' || previous == '!'
                    || previous == '?') {
                return cursor;
            }
        }
        return hardEnd;
    }
}
