package com.citypulse.backend.auth.dto;

public record RefreshResponse(
        String accessToken,
        String refreshToken
) {}
