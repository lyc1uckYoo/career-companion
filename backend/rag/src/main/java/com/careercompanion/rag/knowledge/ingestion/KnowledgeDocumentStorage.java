package com.careercompanion.rag.knowledge.ingestion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
public class KnowledgeDocumentStorage {

    private static final Set<String> EXTENSIONS =
            Set.of("pdf", "doc", "docx", "md", "markdown", "txt");
    private final Path root;

    public KnowledgeDocumentStorage(
            @Value("${career-companion.rag.files-root:${career-companion.files.root:uploads}/knowledge}")
            String root
    ) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public StoredDocument store(byte[] content, String originalName) {
        String extension = extension(originalName);
        String storageName = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(root);
            Path path = resolve(storageName);
            Files.write(
                    path,
                    content,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );
            return new StoredDocument(storageName, path);
        }
        catch (IOException exception) {
            throw KnowledgeIngestionException.storageFailed(exception);
        }
    }

    public byte[] load(String storageName) {
        try {
            return Files.readAllBytes(resolve(storageName));
        }
        catch (IOException exception) {
            throw KnowledgeIngestionException.storageFailed(exception);
        }
    }

    public void delete(String storageName) {
        try {
            Files.deleteIfExists(resolve(storageName));
        }
        catch (IOException exception) {
            throw KnowledgeIngestionException.storageFailed(exception);
        }
    }

    private String extension(String name) {
        int dot = name == null ? -1 : name.lastIndexOf('.');
        if (dot < 0) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(extension)) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        return extension;
    }

    private Path resolve(String storageName) {
        if (storageName == null
                || !storageName.matches("^[0-9a-f-]{36}\\.[a-z]+$")) {
            throw KnowledgeIngestionException.storageFailed(null);
        }
        Path resolved = root.resolve(storageName).normalize();
        if (!resolved.startsWith(root)) {
            throw KnowledgeIngestionException.storageFailed(null);
        }
        return resolved;
    }

    public record StoredDocument(String storageName, Path path) {
    }
}
