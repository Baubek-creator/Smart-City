package kz.shymkent.smartcity.filestorage.infrastructure;

import kz.shymkent.smartcity.filestorage.application.FileStorageService;
import kz.shymkent.smartcity.shared.config.AppFileStorageProperties;
import kz.shymkent.smartcity.shared.exception.ApplicationException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Dev/demo implementation: writes under {@code app.filestorage.local-root} (defaults to
 * {@code ./data/attachments}, a docker-compose volume in production config). Every stored
 * file gets a random UUID-based name -- the original file name is kept only in the DB
 * row ({@code complaint.attachments.file_name}), never used as a path segment, so a
 * crafted file name (e.g. {@code ../../etc/passwd}) can never escape the storage root.
 */
@Component
public class LocalFileStorageService implements FileStorageService {

    private final Path root;

    public LocalFileStorageService(AppFileStorageProperties properties) {
        this.root = Path.of(properties.getLocalRoot()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new ApplicationException("FILESTORAGE_INIT_FAILED",
                    "Could not initialize local file storage at " + root, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public String store(InputStream content, long sizeBytes, String suggestedFileName, String contentType) {
        String extension = switch (contentType) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            default -> throw new kz.shymkent.smartcity.shared.exception.ValidationException("Unsupported upload MIME type.");
        };
        String storageKey = UUID.randomUUID() + extension;
        Path target = root.resolve(storageKey).normalize();
        if (!target.startsWith(root)) {
            // Defense in depth -- should be unreachable given storageKey is always a
            // freshly generated UUID, never derived from user input.
            throw new ApplicationException("FILESTORAGE_INVALID_PATH", "Refusing to write outside the storage root.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        try {
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ApplicationException("FILESTORAGE_WRITE_FAILED", "Could not save the uploaded file.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return storageKey;
    }

    @Override
    public StoredFile retrieve(String storageKey) {
        Path target = root.resolve(storageKey).normalize();
        if (!target.startsWith(root) || !Files.exists(target)) {
            throw new ResourceNotFoundException("The requested file could not be found.");
        }
        try {
            long size = Files.size(target);
            InputStream in = Files.newInputStream(target);
            return new StoredFile(in, size, Files.probeContentType(target));
        } catch (IOException e) {
            throw new ApplicationException("FILESTORAGE_READ_FAILED", "Could not read the requested file.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void delete(String storageKey) {
        Path target = root.resolve(storageKey).normalize();
        if (!root.equals(target.getParent())) throw new IllegalArgumentException("Invalid storage key");
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        // Cap at 10 chars so a pathological "file name" can't be used to smuggle extra path-like content.
        return (dot >= 0 && fileName.length() - dot <= 10) ? fileName.substring(dot) : "";
    }
}
