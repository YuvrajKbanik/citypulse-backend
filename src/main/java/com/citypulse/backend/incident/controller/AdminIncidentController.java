package com.citypulse.backend.incident.controller;

import com.citypulse.backend.common.dto.PageResponse;
import com.citypulse.backend.common.security.UserDetailsImpl;
import com.citypulse.backend.incident.dto.*;
import com.citypulse.backend.incident.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/incidents")
public class AdminIncidentController {

    private final IncidentService incidentService;

    public AdminIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<IncidentListItem>> listAllIncidents(Pageable pageable) {
        var page = incidentService.getAdminIncidents(pageable);
        return ResponseEntity.ok(PageResponse.from(page));
    }

    @GetMapping("/{incidentId}")
    public ResponseEntity<IncidentDetailResponse> getIncidentDetail(@PathVariable UUID incidentId) {
        return ResponseEntity.ok(incidentService.getIncidentDetail(incidentId));
    }

    @PatchMapping("/{incidentId}/category")
    public ResponseEntity<Map<String, Object>> overrideCategory(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @Valid @RequestBody CategoryOverrideRequest request) {

        var result = incidentService.overrideCategory(incidentId, user.getId(),
                request.category(), request.reason());
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/{incidentId}/priority")
    public ResponseEntity<Map<String, Object>> overridePriority(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @Valid @RequestBody PriorityOverrideRequest request) {

        var result = incidentService.overridePriority(incidentId, user.getId(),
                request.priority(), request.reason());
        return ResponseEntity.ok(result);
    }
}
