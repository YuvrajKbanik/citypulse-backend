package com.citypulse.backend.ai.service;

import com.citypulse.backend.ai.client.AiClient;
import com.citypulse.backend.ai.dto.AiAnalysisResponse;
import com.citypulse.backend.ai.dto.AiDebugPrediction;
import com.citypulse.backend.ai.entity.AiAnalysis;
import com.citypulse.backend.ai.entity.AnalysisStatus;
import com.citypulse.backend.ai.repository.AiAnalysisRepository;
import com.citypulse.backend.audit.service.AuditService;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentCategory;
import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.entity.IncidentStatusHistory;
import com.citypulse.backend.incident.repository.IncidentRepository;
import com.citypulse.backend.incident.repository.IncidentStatusHistoryRepository;
import com.citypulse.backend.incident.statemachine.IncidentStateMachine;
import com.citypulse.backend.storage.service.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAnalysisServiceTest {

    @Mock private AiClient aiClient;
    @Mock private AiAnalysisRepository aiAnalysisRepository;
    @Mock private IncidentRepository incidentRepository;
    @Mock private IncidentStatusHistoryRepository statusHistoryRepository;
    @Mock private StorageService storageService;
    @Mock private AuditService auditService;

    private AiAnalysisService aiAnalysisService;
    private IncidentStateMachine stateMachine;

    @BeforeEach
    void setUp() {
        stateMachine = new IncidentStateMachine();
        // TransactionTemplate that simply executes the callback (no real transaction in unit tests).
        // Lenient because tests call analyzeIncident() directly, not triggerAnalysis().
        TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
        lenient().doAnswer(invocation -> {
            invocation.getArgument(0, java.util.function.Consumer.class)
                    .accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        aiAnalysisService = new AiAnalysisService(
                aiClient, aiAnalysisRepository, incidentRepository,
                statusHistoryRepository, stateMachine, storageService,
                auditService, transactionTemplate, 0.55
        );
    }

    private Incident createSubmittedIncident() {
        Incident incident = new Incident();
        incident.setId(UUID.randomUUID());
        incident.setStatus(IncidentStatus.SUBMITTED);
        return incident;
    }

    private AiAnalysisResponse createResponse(String category, double confidence, double severity) {
        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setCategory(category);
        response.setConfidence(confidence);
        response.setSeverity(severity);
        response.setSeverityLabel("MEDIUM");
        response.setModelVersion("citypulse-cls-v1");
        response.setDetectedFeatures(List.of("feature1"));
        response.setDebugAll(List.of(new AiDebugPrediction(category, confidence)));
        return response;
    }

    @Test
    void shouldSetAwaitingReviewWhenConfidenceAboveThreshold() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(createResponse("POTHOLE", 0.96, 8.7));
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.AWAITING_REVIEW, incident.getStatus());
        assertEquals(IncidentCategory.POTHOLE, incident.getCategory());
        assertEquals(IncidentCategory.POTHOLE, incident.getAiCategory());
    }

    @Test
    void shouldSetManualReviewWhenConfidenceBelowThreshold() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(createResponse("POTHOLE", 0.43, 5.0));
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());
    }

    @Test
    void shouldHandleAiFailureGracefully() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenThrow(new RuntimeException("AI service down"));
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());

        ArgumentCaptor<AiAnalysis> captor = ArgumentCaptor.forClass(AiAnalysis.class);
        verify(aiAnalysisRepository, atLeastOnce()).save(captor.capture());
        AiAnalysis savedAnalysis = captor.getAllValues().stream()
                .filter(a -> a.getAnalysisStatus() == AnalysisStatus.FAILED)
                .findFirst().orElseThrow();
        assertEquals(AnalysisStatus.FAILED, savedAnalysis.getAnalysisStatus());
        assertNotNull(savedAnalysis.getErrorMessage());
    }

    @Test
    void shouldHandleAiTimeoutGracefully() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenThrow(new ResourceAccessException("timeout"));
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());

        ArgumentCaptor<AiAnalysis> captor = ArgumentCaptor.forClass(AiAnalysis.class);
        verify(aiAnalysisRepository, atLeastOnce()).save(captor.capture());
        assertTrue(captor.getAllValues().stream()
                .anyMatch(a -> a.getAnalysisStatus() == AnalysisStatus.TIMEOUT));
    }

    @Test
    void shouldRejectInvalidAiCategory() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(createResponse("GARBAGE_DUMPING", 0.90, 5.0));
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());
    }

    @Test
    void shouldExtractHighestConfidenceFromDebugAll() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        AiAnalysisResponse response = new AiAnalysisResponse();
        // Top-level default category/confidence that might be returned by a static wrapper
        response.setCategory("GARBAGE");
        response.setConfidence(0.92);
        response.setSeverity(4.8);
        response.setSeverityLabel("MEDIUM");
        response.setModelVersion("citypulse-cls-v1");
        response.setDetectedFeatures(List.of("pavement_cracking", "pedestrian_hazard"));
        response.setDebugAll(List.of(
                new AiDebugPrediction("DAMAGED_SIDEWALK", 0.937),
                new AiDebugPrediction("WATERLOGGING", 0.027),
                new AiDebugPrediction("BROKEN_STREETLIGHT", 0.015)
        ));

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(response);
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.AWAITING_REVIEW, incident.getStatus());
        assertEquals(IncidentCategory.DAMAGED_SIDEWALK, incident.getCategory());
        assertEquals(IncidentCategory.DAMAGED_SIDEWALK, incident.getAiCategory());

        ArgumentCaptor<AiAnalysis> captor = ArgumentCaptor.forClass(AiAnalysis.class);
        verify(aiAnalysisRepository, atLeastOnce()).save(captor.capture());
        AiAnalysis savedAnalysis = captor.getAllValues().stream()
                .filter(a -> a.getAnalysisStatus() == AnalysisStatus.SUCCESS)
                .findFirst().orElseThrow();

        assertEquals("DAMAGED_SIDEWALK", savedAnalysis.getPredictedCategory());
        assertEquals(0, BigDecimal.valueOf(0.937).compareTo(savedAnalysis.getConfidence()));
        assertEquals(0, BigDecimal.valueOf(4.8).compareTo(savedAnalysis.getSeverity()));
    }

    @Test
    void shouldPreserveDifferentConfidenceValuesAndSetCorrectStatus() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setSeverity(3.2);
        response.setSeverityLabel("LOW");
        response.setModelVersion("citypulse-cls-v1");
        response.setDebugAll(List.of(
                new AiDebugPrediction("WATERLOGGING", 0.785),
                new AiDebugPrediction("POTHOLE", 0.150)
        ));

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(response);
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.AWAITING_REVIEW, incident.getStatus());
        assertEquals(IncidentCategory.WATERLOGGING, incident.getCategory());

        ArgumentCaptor<AiAnalysis> captor = ArgumentCaptor.forClass(AiAnalysis.class);
        verify(aiAnalysisRepository, atLeastOnce()).save(captor.capture());
        AiAnalysis saved = captor.getAllValues().stream()
                .filter(a -> a.getAnalysisStatus() == AnalysisStatus.SUCCESS)
                .findFirst().orElseThrow();

        assertEquals(0, BigDecimal.valueOf(0.785).compareTo(saved.getConfidence()));
    }

    @Test
    void shouldHandleLowConfidenceFromDebugAllAndSetManualReview() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setSeverity(3.0);
        response.setSeverityLabel("LOW");
        response.setModelVersion("citypulse-cls-v1");
        response.setDebugAll(List.of(
                new AiDebugPrediction("POTHOLE", 0.420),
                new AiDebugPrediction("DAMAGED_SIDEWALK", 0.310),
                new AiDebugPrediction("WATERLOGGING", 0.120)
        ));

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(response);
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());

        ArgumentCaptor<AiAnalysis> captor = ArgumentCaptor.forClass(AiAnalysis.class);
        verify(aiAnalysisRepository, atLeastOnce()).save(captor.capture());
        AiAnalysis saved = captor.getAllValues().stream()
                .filter(a -> a.getAnalysisStatus() == AnalysisStatus.SUCCESS)
                .findFirst().orElseThrow();

        assertEquals(0, BigDecimal.valueOf(0.420).compareTo(saved.getConfidence()));
    }

    @Test
    void shouldRejectInvalidCategoryInDebugAll() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = createSubmittedIncident();
        incident.setId(incidentId);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setSeverity(5.0);
        response.setSeverityLabel("MEDIUM");
        response.setModelVersion("citypulse-cls-v1");
        response.setDebugAll(List.of(
                new AiDebugPrediction("GARBAGE_DUMPING", 0.950)
        ));

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(storageService.retrieve(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        when(aiClient.analyze(any(), anyString())).thenReturn(response);
        when(aiAnalysisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(statusHistoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        aiAnalysisService.analyzeIncident(incidentId, "test/key.jpg");

        assertEquals(IncidentStatus.MANUAL_REVIEW, incident.getStatus());
    }
}
