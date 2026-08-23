package com.citypulse.backend.ai.repository;

import com.citypulse.backend.ai.dto.AiDebugPrediction;
import com.citypulse.backend.ai.entity.AiAnalysis;
import com.citypulse.backend.ai.entity.AnalysisStatus;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.entity.UserRole;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentCategory;
import com.citypulse.backend.incident.entity.IncidentStatus;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class AiAnalysisPersistenceTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private AiAnalysisRepository aiAnalysisRepository;

    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    @Test
    void shouldPersistAndRetrieveAiAnalysisWithJsonFields() {
        // Create user
        User citizen = new User("John Citizen", "john@example.com", "+1000000000", "hash123", UserRole.CITIZEN);
        entityManager.persist(citizen);

        // Create incident
        Point location = geometryFactory.createPoint(new Coordinate(77.5946, 12.9716));
        Incident incident = new Incident();
        incident.setIncidentNumber("CP-2026-000001");
        incident.setCitizen(citizen);
        incident.setStatus(IncidentStatus.SUBMITTED);
        incident.setLocation(location);
        entityManager.persist(incident);

        // Create AiAnalysis with List<AiDebugPrediction> in debugData
        AiAnalysis analysis = new AiAnalysis();
        analysis.setIncident(incident);
        analysis.setModelVersion("citypulse-cls-v1");
        analysis.setPredictedCategory("WATERLOGGING");
        analysis.setConfidence(BigDecimal.valueOf(0.993));
        analysis.setSeverity(BigDecimal.valueOf(7.5));
        analysis.setSeverityLabel("HIGH");
        analysis.setAnalysisStatus(AnalysisStatus.SUCCESS);
        analysis.setDetectedFeatures(List.of("water_accumulation", "road_submerged"));
        analysis.setDebugData(List.of(
                new AiDebugPrediction("WATERLOGGING", 0.993),
                new AiDebugPrediction("POTHOLE", 0.005),
                new AiDebugPrediction("DAMAGED_SIDEWALK", 0.002)
        ));

        AiAnalysis saved = aiAnalysisRepository.save(analysis);
        entityManager.flush();
        entityManager.clear();

        AiAnalysis retrieved = aiAnalysisRepository.findById(saved.getId()).orElseThrow();

        assertEquals("WATERLOGGING", retrieved.getPredictedCategory());
        assertEquals(0, BigDecimal.valueOf(0.993).compareTo(retrieved.getConfidence()));
        assertEquals(0, BigDecimal.valueOf(7.5).compareTo(retrieved.getSeverity()));
        assertEquals(AnalysisStatus.SUCCESS, retrieved.getAnalysisStatus());
        assertNotNull(retrieved.getDetectedFeatures());
        assertEquals(2, retrieved.getDetectedFeatures().size());
        assertTrue(retrieved.getDetectedFeatures().contains("water_accumulation"));

        assertNotNull(retrieved.getDebugData());
        assertEquals(3, retrieved.getDebugData().size());
        assertEquals("WATERLOGGING", retrieved.getDebugData().get(0).getCategory());
        assertEquals(0.993, retrieved.getDebugData().get(0).getConfidence());
    }
}
