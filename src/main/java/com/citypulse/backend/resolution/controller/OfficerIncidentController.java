package com.citypulse.backend.resolution.controller;

import com.citypulse.backend.common.security.UserDetailsImpl;
import com.citypulse.backend.resolution.service.ResolutionService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/incidents")
public class OfficerIncidentController {

    private final ResolutionService resolutionService;

    public OfficerIncidentController(ResolutionService resolutionService) {
        this.resolutionService = resolutionService;
    }

    @PostMapping("/{incidentId}/start")
    public ResponseEntity<Map<String, Object>> startWork(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId) {
        return ResponseEntity.ok(resolutionService.startWork(incidentId, user.getId()));
    }

    @PostMapping(value = "/{incidentId}/resolve", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> resolveIncident(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "description", required = false) String description) {
        return ResponseEntity.ok(resolutionService.resolveIncident(incidentId, user.getId(), image, description));
    }
}
