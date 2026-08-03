package com.careercompanion.rag.knowledge.ingestion;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public class KnowledgeIngestionException extends ApiException {

    private KnowledgeIngestionException(
            HttpStatus status,
            String code,
            String message,
            Throwable cause
    ) {
        super(status, code, message);
        if (cause != null) {
            initCause(cause);
        }
    }

    public static KnowledgeIngestionException unsupportedDocument() {
        return new KnowledgeIngestionException(
                HttpStatus.BAD_REQUEST,
                "KNOWLEDGE_DOCUMENT_UNSUPPORTED",
                "Only PDF, Word, Markdown and text documents are supported",
                null
        );
    }

    public static KnowledgeIngestionException emptyDocument() {
        return new KnowledgeIngestionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "KNOWLEDGE_DOCUMENT_EMPTY",
                "The document contains no indexable text",
                null
        );
    }

    public static KnowledgeIngestionException parseFailed(Throwable cause) {
        return new KnowledgeIngestionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "KNOWLEDGE_DOCUMENT_PARSE_FAILED",
                "The document could not be parsed",
                cause
        );
    }

    public static KnowledgeIngestionException textLimitExceeded(
            Throwable cause
    ) {
        return new KnowledgeIngestionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "KNOWLEDGE_DOCUMENT_TEXT_LIMIT_EXCEEDED",
                "The extracted document text exceeds the configured limit",
                cause
        );
    }

    public static KnowledgeIngestionException parseTimeout(Throwable cause) {
        return new KnowledgeIngestionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "KNOWLEDGE_DOCUMENT_PARSE_TIMEOUT",
                "The document parser exceeded the configured time limit",
                cause
        );
    }

    public static KnowledgeIngestionException storageFailed(Throwable cause) {
        return new KnowledgeIngestionException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "KNOWLEDGE_STORAGE_UNAVAILABLE",
                "Knowledge document storage is unavailable",
                cause
        );
    }

    public static KnowledgeIngestionException notFound() {
        return new KnowledgeIngestionException(
                HttpStatus.NOT_FOUND,
                "KNOWLEDGE_DOCUMENT_NOT_FOUND",
                "Knowledge base or document was not found",
                null
        );
    }

    public static KnowledgeIngestionException duplicate() {
        return new KnowledgeIngestionException(
                HttpStatus.CONFLICT,
                "KNOWLEDGE_DOCUMENT_UNCHANGED",
                "The uploaded document content has not changed",
                null
        );
    }

    public static KnowledgeIngestionException busy() {
        return new KnowledgeIngestionException(
                HttpStatus.CONFLICT,
                "KNOWLEDGE_DOCUMENT_BUSY",
                "The document already has an ingestion task in progress",
                null
        );
    }

    public static KnowledgeIngestionException providerFailed(Throwable cause) {
        return new KnowledgeIngestionException(
                HttpStatus.BAD_GATEWAY,
                "KNOWLEDGE_INDEX_PROVIDER_FAILED",
                "Embedding or vector storage provider is unavailable",
                cause
        );
    }
}
