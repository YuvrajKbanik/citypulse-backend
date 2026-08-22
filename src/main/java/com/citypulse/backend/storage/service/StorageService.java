package com.citypulse.backend.storage.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for binary file storage.
 * MVP uses local filesystem; production can swap to S3.
 */
public interface StorageService {

    /**
     * Store a file and return the storage key.
     * @param file the uploaded file
     * @param prefix path prefix (e.g., "incidents/{id}/primary")
     * @return the generated storage key
     */
    String store(MultipartFile file, String prefix);

    /**
     * Store raw bytes and return the storage key.
     */
    String store(byte[] data, String originalFilename, String prefix);

    /**
     * Retrieve a file by its storage key.
     */
    Resource retrieve(String storageKey);

    /**
     * Delete a file by its storage key.
     */
    void delete(String storageKey);

    /**
     * Check if a file exists.
     */
    boolean exists(String storageKey);
}
