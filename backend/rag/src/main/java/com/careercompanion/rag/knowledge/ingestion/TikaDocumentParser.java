package com.careercompanion.rag.knowledge.ingestion;

import jakarta.annotation.PreDestroy;
import org.apache.tika.Tika;
import org.apache.tika.exception.WriteLimitReachedException;
import org.apache.tika.exception.TikaException;
import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class TikaDocumentParser implements DocumentParser {

    private static final Set<String> EXTENSIONS =
            Set.of("pdf", "doc", "docx", "md", "markdown", "txt");
    private static final int DEFAULT_MAX_CHARACTERS = 2_000_000;
    private static final long DEFAULT_TIMEOUT_MILLIS = 15_000L;
    private final Tika tika = new Tika();
    private final int maxCharacters;
    private final long timeoutMillis;
    private final ExecutorService executor;

    public TikaDocumentParser() {
        this(DEFAULT_MAX_CHARACTERS, DEFAULT_TIMEOUT_MILLIS);
    }

    @Autowired
    public TikaDocumentParser(
            @Value("${career-companion.rag.parser.max-characters:2000000}")
            int maxCharacters,
            @Value("${career-companion.rag.parser.timeout-ms:15000}")
            long timeoutMillis
    ) {
        this.maxCharacters = Math.max(1, maxCharacters);
        this.timeoutMillis = Math.max(100L, timeoutMillis);
        this.executor = Executors.newFixedThreadPool(
                2,
                daemonThreadFactory()
        );
    }

    @Override
    public ParsedDocument parse(
            byte[] content,
            String fileName,
            String declaredMediaType
    ) {
        if (content == null || content.length == 0
                || fileName == null || !supported(fileName)) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        Future<ParsedDocument> future = executor.submit(
                () -> parseSafely(content, fileName, declaredMediaType)
        );
        try {
            return future.get(timeoutMillis, TimeUnit.MILLISECONDS);
        }
        catch (TimeoutException exception) {
            future.cancel(true);
            throw KnowledgeIngestionException.parseTimeout(exception);
        }
        catch (InterruptedException exception) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw KnowledgeIngestionException.parseTimeout(exception);
        }
        catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof KnowledgeIngestionException ingestion) {
                throw ingestion;
            }
            throw KnowledgeIngestionException.parseFailed(cause);
        }
    }

    private ParsedDocument parseSafely(
            byte[] content,
            String fileName,
            String declaredMediaType
    ) {
        Metadata metadata = new Metadata();
        metadata.set("resourceName", fileName);
        if (declaredMediaType != null && !declaredMediaType.isBlank()) {
            metadata.set("Content-Type", declaredMediaType);
        }
        ParseContext context = new ParseContext();
        context.set(
                EmbeddedDocumentExtractor.class,
                new RejectEmbeddedDocuments()
        );
        try (TikaInputStream input = TikaInputStream.get(content, metadata)) {
            BodyContentHandler handler =
                    new BodyContentHandler(maxCharacters);
            new AutoDetectParser().parse(input, handler, metadata, context);
            String cleaned = TextCleaner.clean(handler.toString());
            if (cleaned.isBlank()) {
                throw KnowledgeIngestionException.emptyDocument();
            }
            String detected = metadata.get("Content-Type");
            if (detected == null || detected.isBlank()) {
                detected = tika.detect(content, fileName);
            }
            return new ParsedDocument(cleaned, detected, "apache-tika");
        }
        catch (IOException | TikaException | SAXException exception) {
            if (WriteLimitReachedException.isWriteLimitReached(exception)) {
                throw KnowledgeIngestionException.textLimitExceeded(exception);
            }
            throw KnowledgeIngestionException.parseFailed(exception);
        }
    }

    private ThreadFactory daemonThreadFactory() {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(
                    runnable,
                    "knowledge-tika-" + sequence.incrementAndGet()
            );
            thread.setDaemon(true);
            return thread;
        };
    }

    @PreDestroy
    public void close() {
        executor.shutdownNow();
    }

    private static final class RejectEmbeddedDocuments
            implements EmbeddedDocumentExtractor {

        @Override
        public boolean shouldParseEmbedded(Metadata metadata) {
            return false;
        }

        @Override
        public void parseEmbedded(
                InputStream stream,
                ContentHandler handler,
                Metadata metadata,
                boolean outputHtml
        ) {
            // Embedded attachments are not part of the indexable document.
        }
    }

    private boolean supported(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 && EXTENSIONS.contains(
                fileName.substring(dot + 1).toLowerCase(Locale.ROOT)
        );
    }
}
