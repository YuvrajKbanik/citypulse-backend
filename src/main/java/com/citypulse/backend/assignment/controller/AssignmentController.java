package com.citypulse.backend.assignment.controller;

import com.citypulse.backend.assignment.dto.AssignmentRequest;
import com.citypulse.backend.assignment.service.AssignmentService;
import com.citypulse.backend.common.security.UserDetailsImpl;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping("/incidents/{incidentId}/assign")
    public ResponseEntity<Map<String, Object>> assignIncident(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID incidentId,
            @Valid @RequestBody AssignmentRequest request) {
        return ResponseEntity.ok(assignmentService.assignIncident(incidentId, user.getId(), request));
    }

    @GetMapping("/departments")
    public ResponseEntity<List<Map<String, Object>>> getDepartments() {
        return ResponseEntity.ok(assignmentService.getDepartments());
    }

    @GetMapping("/departments/{departmentId}/divisions")
    public ResponseEntity<List<Map<String, Object>>> getDivisions(@PathVariable UUID departmentId) {
        return ResponseEntity.ok(assignmentService.getDivisions(departmentId));
    }

    @GetMapping("/divisions/{divisionId}/teams")
    public ResponseEntity<List<Map<String, Object>>> getTeams(@PathVariable UUID divisionId) {
        return ResponseEntity.ok(assignmentService.getTeams(divisionId));
    }
}
