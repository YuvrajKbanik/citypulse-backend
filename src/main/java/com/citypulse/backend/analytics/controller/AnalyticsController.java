package com.citypulse.backend.analytics.controller;

import com.citypulse.backend.analytics.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview() {
        return ResponseEntity.ok(analyticsService.getOverview());
    }

    @GetMapping("/categories")
    public ResponseEntity<Map<String, Object>> getCategoryDistribution() {
        return ResponseEntity.ok(analyticsService.getCategoryDistribution());
    }

    @GetMapping("/severity")
    public ResponseEntity<Map<String, Object>> getSeverityDistribution() {
        return ResponseEntity.ok(analyticsService.getSeverityDistribution());
    }
}
