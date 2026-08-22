package com.citypulse.backend.incident.controller;

import com.citypulse.backend.storage.service.StorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/images")
public class ImageController {

    private final StorageService storageService;

    public ImageController(StorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/**")
    public ResponseEntity<Resource> getImage(jakarta.servlet.http.HttpServletRequest request) {
        // Extract the storage key from the full path after /api/v1/images/
        String fullPath = request.getRequestURI();
        String storageKey = fullPath.substring("/api/v1/images/".length());

        Resource resource = storageService.retrieve(storageKey);

        // Determine content type from extension
        String contentType = determineContentType(storageKey);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .body(resource);
    }

    private String determineContentType(String storageKey) {
        String lower = storageKey.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }
}
