package com.citypulse.backend.storage.impl;

import com.citypulse.backend.storage.service.StorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class LocalFileStorageService implements StorageService {

    private final Path basePath;

    public LocalFileStorageService(@Value("${citypulse.storage.local.base-path}") String basePath) {
        this.basePath = Paths.get(basePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.basePath);
        } catch (IOException e) {
            throw new RuntimeException("Could not create storage directory: " + basePath, e);
        }
    }

    @Override
    public String store(MultipartFile file, String prefix) {
        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "image");
        String extension = getExtension(originalFilename);
        String storageKey = prefix + "/" + UUID.randomUUID() + extension;

        Path targetPath = basePath.resolve(storageKey).normalize();
        if (!targetPath.startsWith(basePath)) {
            throw new RuntimeException("Cannot store file outside storage directory");
        }

        try {
            Files.createDirectories(targetPath.getParent());
            try (InputStream is = file.getInputStream()) {
                Files.copy(is, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file: " + e.getMessage(), e);
        }

        return storageKey;
    }

    @Override
    public String store(byte[] data, String originalFilename, String prefix) {
        String extension = getExtension(originalFilename);
        String storageKey = prefix + "/" + UUID.randomUUID() + extension;

        Path targetPath = basePath.resolve(storageKey).normalize();
        if (!targetPath.startsWith(basePath)) {
            throw new RuntimeException("Cannot store file outside storage directory");
        }

        try {
            Files.createDirectories(targetPath.getParent());
            Files.write(targetPath, data);
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file: " + e.getMessage(), e);
        }

        return storageKey;
    }

    @Override
    public Resource retrieve(String storageKey) {
        Path filePath = basePath.resolve(storageKey).normalize();
        if (!filePath.startsWith(basePath)) {
            throw new RuntimeException("Invalid storage key");
        }
        Resource resource = new FileSystemResource(filePath);
        if (!resource.exists()) {
            throw new RuntimeException("File not found: " + storageKey);
        }
        return resource;
    }

    @Override
    public void delete(String storageKey) {
        Path filePath = basePath.resolve(storageKey).normalize();
        if (!filePath.startsWith(basePath)) {
            return;
        }
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete file: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists(String storageKey) {
        Path filePath = basePath.resolve(storageKey).normalize();
        return filePath.startsWith(basePath) && Files.exists(filePath);
    }

    private String getExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex > 0 ? filename.substring(dotIndex) : "";
    }
}
