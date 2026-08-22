package com.citypulse.backend.incident.dto;

import java.time.Instant;
import java.util.UUID;

public record IncidentListItem(
        UUID incidentId,
        String incidentNumber,
        String category,
        String status,
        String priority,
        String imageUrl,
        double latitude,
        double longitude,
        Instant createdAt,
        Instant updatedAt
) {}
