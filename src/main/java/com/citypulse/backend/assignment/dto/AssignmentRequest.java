package com.citypulse.backend.assignment.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignmentRequest(
        @NotNull(message = "Department ID is required") UUID departmentId,
        @NotNull(message = "Division ID is required") UUID divisionId,
        @NotNull(message = "Team ID is required") UUID teamId,
        String notes
) {}
