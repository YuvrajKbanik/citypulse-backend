package com.citypulse.backend.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyRequest(
        @NotBlank(message = "Outcome is required")
        @Pattern(regexp = "CONFIRMED|REJECTED", message = "Outcome must be CONFIRMED or REJECTED")
        String outcome
) {}
