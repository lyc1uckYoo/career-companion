package com.careercompanion.rag.knowledge.ingestion;

import java.text.Normalizer;

public final class TextCleaner {

    private TextCleaner() {
    }

    public static String clean(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        StringBuilder result = new StringBuilder(normalized.length());
        int emptyLines = 0;
        for (String rawLine : normalized.split("\n", -1)) {
            String line = rawLine.replaceAll("[\\t\\x0B\\f ]+", " ").trim();
            if (line.isEmpty()) {
                emptyLines++;
                if (emptyLines <= 1 && !result.isEmpty()) {
                    result.append('\n');
                }
            }
            else {
                emptyLines = 0;
                result.append(line).append('\n');
            }
        }
        return result.toString().trim();
    }
}
