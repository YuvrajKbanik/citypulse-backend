package com.citypulse.backend.incident.dto;

import java.time.Instant;

public record TimelineEntry(
        String status,
        Instant timestamp,
        String actor,
        String details
) {}
