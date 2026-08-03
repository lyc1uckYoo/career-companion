package com.careercompanion.rag.knowledge.ingestion;

public interface DocumentParser {

    ParsedDocument parse(byte[] content, String fileName, String mediaType);

    record ParsedDocument(String text, String mediaType, String parserName) {
    }
}
