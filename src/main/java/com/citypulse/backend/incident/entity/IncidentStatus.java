package com.citypulse.backend.incident.entity;

public enum IncidentStatus {
    SUBMITTED,
    AI_ANALYSIS,
    AWAITING_REVIEW,
    MANUAL_REVIEW,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    CITIZEN_VERIFICATION,
    CLOSED,
    REOPENED
}
