package com.citypulse.backend.incident.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IncidentDetailResponse(
        UUID incidentId,
        String incidentNumber,
        String category,
        String status,
        String priority,
        Double severity,
        String description,
        double latitude,
        double longitude,
        Double accuracy,
        String imageUrl,
        List<String> additionalImages,
        Instant createdAt,
        Instant updatedAt,
        AiAnalysisDto aiAnalysis,
        AssignmentDto assignment,
        List<TimelineEntry> timeline
) {
    public record AiAnalysisDto(
            String predictedCategory,
            Double confidence,
            Double severity,
            String severityLabel,
            List<String> detectedFeatures,
            String modelVersion,
            String analysisStatus,
            Instant analyzedAt
    ) {}

    public record AssignmentDto(
            UUID assignmentId,
            DepartmentRef department,
            DivisionRef division,
            TeamRef team,
            String assignedBy,
            Instant assignedAt,
            String notes
    ) {}

    public record DepartmentRef(UUID id, String name) {}
    public record DivisionRef(UUID id, String name) {}
    public record TeamRef(UUID id, String name) {}
}
