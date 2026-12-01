package kz.shymkent.smartcity.filestorage.application;

import java.io.InputStream;

/**
 * Phase 6's File Storage module, minimal but real interface: complaint attachments
 * (mini-project #1) go through this, never touch a filesystem path directly from the
 * complaint module. {@link kz.shymkent.smartcity.filestorage.infrastructure.LocalFileStorageService}
 * is the only implementation right now (dev/demo); an S3-compatible adapter is the
 * documented next step for production (see infrastructure/package-info.java) and would
 * implement this exact same interface, so nothing above this layer would need to change.
 */
public interface FileStorageService {

    /** @return an opaque storage key -- never a raw filesystem path -- to persist
     *  alongside the owning entity (e.g. {@code complaint.attachments.storage_key}). */
    void delete(String storageKey);

    String store(InputStream content, long sizeBytes, String suggestedFileName, String contentType);

    StoredFile retrieve(String storageKey);

    record StoredFile(InputStream content, long sizeBytes, String contentType) {
    }
}
