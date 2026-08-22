package com.citypulse.backend.incident.entity;

/**
 * System incident categories.
 * AI-produced categories (first 6) + operator-only manual override categories.
 */
public enum IncidentCategory {
    // AI-produced categories
    BROKEN_STREETLIGHT,
    DAMAGED_SIDEWALK,
    FALLEN_TREE,
    GARBAGE,
    POTHOLE,
    WATERLOGGING,

    // Operator manual override only (not AI-produced)
    ILLEGAL_DUMPING,
    SEWAGE_OVERFLOW,
    OTHER,
    UNKNOWN
}
