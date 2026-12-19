package com.reloop.market.adapter;

import com.reloop.market.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Component
public class LocalFileStorageAdapter implements FileStorageAdapter {

    private static final Map<String, String> EXTENSION_BY_MIME = Map.of(
        "image/jpeg", ".jpg",
        "image/png", ".png",
        "image/webp", ".webp",
        "image/gif", ".gif"
    );

    private final Path uploadRoot;
    private final long maxBytes;

    public LocalFileStorageAdapter(
        @Value("${app.storage.upload-dir:./uploads}") String uploadDir,
        @Value("${app.storage.max-file-size-mb:10}") long maxFileSizeMb
    ) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxBytes = maxFileSizeMb * 1024L * 1024L;
        try {
            Files.createDirectories(this.uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directory: " + this.uploadRoot, ex);
        }
    }

    @Override
    public StoredFile storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Image file must not be empty");
        }
        String originalName = sanitizeFilename(file.getOriginalFilename());
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException(
                "Image '" + originalName + "' exceeds maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB"
            );
        }

        // Detect actual image format from file magic bytes so valid images with mismatched extensions or browser MIME aliases still work safely.
        String detectedMime = detectImageMimeType(file, originalName);
        String ext = EXTENSION_BY_MIME.get(detectedMime);
        String storedFilename = UUID.randomUUID() + ext;
        Path target = uploadRoot.resolve(storedFilename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("Invalid target file path");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file", ex);
        }

        return new StoredFile(
            storedFilename,
            "/api/files/" + storedFilename,
            originalName,
            detectedMime,
            file.getSize()
        );
    }

    @Override
    public Resource loadAsResource(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ResourceNotFoundException("File not found");
        }
        Path file = uploadRoot.resolve(filename).normalize();
        if (!file.startsWith(uploadRoot) || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("File not found: " + filename);
        }
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("File not readable: " + filename);
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("File not found: " + filename);
        }
    }

    @Override
    public void deleteIfExists(String fileUrl) {
        if (fileUrl == null || !fileUrl.startsWith("/api/files/")) {
            return;
        }
        String filename = fileUrl.substring("/api/files/".length());
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return;
        }
        Path target = uploadRoot.resolve(filename).normalize();
        if (target.startsWith(uploadRoot)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // Best-effort cleanup
            }
        }
    }

    private String detectImageMimeType(MultipartFile file, String originalName) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(12);
            if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
                return "image/jpeg";
            }
            if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
                return "image/png";
            }
            if (header.length >= 12
                && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
                return "image/webp";
            }
            if (header.length >= 6
                && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                && header[3] == '8' && (header[4] == '7' || header[4] == '9') && header[5] == 'a') {
                return "image/gif";
            }
            throw new IllegalArgumentException(
                "Unsupported or invalid image file '" + originalName + "'. Please upload a valid JPEG, PNG, WEBP, or GIF image."
            );
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to inspect uploaded file '" + originalName + "'");
        }
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) {
            return "upload";
        }
        String base = Paths.get(original).getFileName().toString();
        return base.length() > 200 ? base.substring(0, 200) : base;
    }
}
