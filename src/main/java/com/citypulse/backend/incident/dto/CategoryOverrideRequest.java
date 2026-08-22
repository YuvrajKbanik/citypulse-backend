package com.citypulse.backend.incident.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoryOverrideRequest(
        @NotBlank(message = "Category is required")
        String category,
        String reason
) {}
