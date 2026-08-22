package com.citypulse.backend.incident.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IncidentResponse(
        UUID incidentId,
        String incidentNumber,
        String status,
        String category,
        String description,
        double latitude,
        double longitude,
        String imageUrl,
        Instant createdAt
) {}
