package com.careercompanion.recruitment.storage.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class LocalImageStorageService {

    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final int MAX_DIMENSION = 4096;
    private static final Pattern STORAGE_NAME = Pattern.compile(
            "^[0-9a-f-]{36}\\.(png|jpg|gif)$"
    );
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "png", "image/png",
            "jpg", "image/jpeg",
            "gif", "image/gif"
    );

    private final Path root;

    public LocalImageStorageService(
            @Value("${career-companion.files.root:uploads}") String root
    ) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public StoredImage store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw invalid();
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "FILE_TOO_LARGE",
                    "Image size must not exceed 5 MB"
            );
        }
        try {
            byte[] bytes = file.getBytes();
            String extension = detectExtension(bytes);
            String storageName = UUID.randomUUID() + "." + extension;
            Files.createDirectories(root);
            Path target = resolve(storageName);
            Files.write(
                    target,
                    bytes,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );
            return new StoredImage(
                    storageName,
                    CONTENT_TYPES.get(extension),
                    bytes.length
            );
        }
        catch (ApiException exception) {
            throw exception;
        }
        catch (IOException exception) {
            throw unavailable();
        }
    }

    public StoredFile load(String storageName) {
        if (storageName == null
                || !STORAGE_NAME.matcher(storageName).matches()) {
            throw notFound();
        }
        Path file = resolve(storageName);
        if (!Files.isRegularFile(file)) {
            throw notFound();
        }
        try {
            String extension = storageName.substring(
                    storageName.lastIndexOf('.') + 1
            );
            return new StoredFile(
                    Files.readAllBytes(file),
                    CONTENT_TYPES.get(extension)
            );
        }
        catch (IOException exception) {
            throw unavailable();
        }
    }

    private String detectExtension(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(
                new ByteArrayInputStream(bytes)
        )) {
            if (input == null) {
                throw invalid();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalid();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1
                        || width > MAX_DIMENSION
                        || height > MAX_DIMENSION) {
                    throw invalid();
                }
                String format = reader.getFormatName()
                        .toLowerCase(Locale.ROOT);
                return switch (format) {
                    case "jpeg", "jpg" -> "jpg";
                    case "png" -> "png";
                    case "gif" -> "gif";
                    default -> throw invalid();
                };
            }
            finally {
                reader.dispose();
            }
        }
        catch (IOException exception) {
            throw invalid();
        }
    }

    private Path resolve(String storageName) {
        Path resolved = root.resolve(storageName).normalize();
        if (!resolved.startsWith(root)) {
            throw notFound();
        }
        return resolved;
    }

    private ApiException invalid() {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "FILE_INVALID",
                "Only PNG, JPEG and GIF images up to 4096×4096 are supported"
        );
    }

    private ApiException notFound() {
        return new ApiException(
                HttpStatus.NOT_FOUND,
                "FILE_NOT_FOUND",
                "Image was not found"
        );
    }

    private ApiException unavailable() {
        return new ApiException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "FILE_STORAGE_UNAVAILABLE",
                "Image storage is unavailable"
        );
    }

    public record StoredImage(
            String storageName,
            String contentType,
            long size
    ) {
    }

    public record StoredFile(byte[] bytes, String contentType) {
    }
}
