package com.citypulse.backend.incident.controller;

import com.citypulse.backend.common.dto.PageResponse;
import com.citypulse.backend.common.security.UserDetailsImpl;
import com.citypulse.backend.incident.dto.*;
import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/incidents")
public class CitizenIncidentController {

    private final IncidentService incidentService;

    public CitizenIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IncidentResponse> createIncident(
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestParam("image") MultipartFile image,
            @RequestParam("latitude") double latitude,
            @RequestParam("longitude") double longitude,
            @RequestParam(value = "accuracy", required = false) BigDecimal accuracy,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "category", required = false) String category) {

        IncidentResponse response = incidentService.createIncident(
                user.getId(), image, latitude, longitude, accuracy, description, category);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<PageResponse<IncidentListItem>> listMyIncidents(
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestParam(value = "status", required = false) String status,
            Pageable pageable) {

        IncidentStatus statusEnum = status != null ? IncidentStatus.valueOf(status) : null;
        var page = incidentService.getCitizenIncidents(user.getId(), statusEnum, pageable);
        return ResponseEntity.ok(PageResponse.from(page));
    }

    @GetMapping("/{incidentId}")
    public ResponseEntity<IncidentDetailResponse> getIncidentDetail(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId) {

        // Citizens can only see own incidents; operators/admins handled by admin controller
        if ("CITIZEN".equals(user.getRole())) {
            incidentService.verifyOwnership(incidentId, user.getId());
        }
        return ResponseEntity.ok(incidentService.getIncidentDetail(incidentId));
    }

    @PostMapping("/{incidentId}/verify")
    public ResponseEntity<Map<String, Object>> verifyIncident(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @Valid @RequestBody VerifyRequest request) {

        var result = incidentService.verifyIncident(incidentId, user.getId(), request.outcome());
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{incidentId}/reopen")
    public ResponseEntity<Map<String, Object>> reopenIncident(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @RequestBody(required = false) ReopenRequest request) {

        String reason = request != null ? request.reason() : null;
        var result = incidentService.reopenIncident(incidentId, user.getId(), reason);
        return ResponseEntity.ok(result);
    }
}
