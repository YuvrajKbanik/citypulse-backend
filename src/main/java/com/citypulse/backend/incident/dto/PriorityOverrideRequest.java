package com.citypulse.backend.incident.dto;

import jakarta.validation.constraints.NotBlank;

public record PriorityOverrideRequest(
        @NotBlank(message = "Priority is required")
        String priority,
        String reason
) {}
