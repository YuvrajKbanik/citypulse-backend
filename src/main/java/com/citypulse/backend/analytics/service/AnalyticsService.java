package com.citypulse.backend.analytics.service;

import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.repository.IncidentRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AnalyticsService {

    private final IncidentRepository incidentRepository;

    public AnalyticsService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    public Map<String, Object> getOverview() {
        long total = incidentRepository.count();
        long open = incidentRepository.countByStatusIn(
                List.of(IncidentStatus.SUBMITTED, IncidentStatus.AI_ANALYSIS,
                        IncidentStatus.AWAITING_REVIEW, IncidentStatus.MANUAL_REVIEW,
                        IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS));

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalIncidents", total);
        overview.put("openIncidents", open);
        overview.put("resolvedLast24h", 0); // simplified for MVP
        overview.put("submittedLast24h", 0);
        return overview;
    }

    public Map<String, Object> getCategoryDistribution() {
        Map<String, Long> categories = new LinkedHashMap<>();
        incidentRepository.countByCategory().forEach(row ->
                categories.put(row[0].toString(), (Long) row[1]));
        return Map.of("categories", categories);
    }

    public Map<String, Object> getSeverityDistribution() {
        Map<String, Long> distribution = new LinkedHashMap<>();
        incidentRepository.countByPriority().forEach(row ->
                distribution.put(row[0].toString(), (Long) row[1]));
        return Map.of("distribution", distribution);
    }
}
