package com.citypulse.backend.auth.dto;

import java.time.Instant;
import java.util.UUID;

public record RegisterResponse(
        UUID userId,
        String name,
        String email,
        String role,
        Instant createdAt
) {}
