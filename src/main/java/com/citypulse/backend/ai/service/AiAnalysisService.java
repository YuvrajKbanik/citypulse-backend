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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AiAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AiAnalysisService.class);

    private static final Set<String> VALID_AI_CATEGORIES = Set.of(
            "BROKEN_STREETLIGHT", "DAMAGED_SIDEWALK", "FALLEN_TREE",
            "GARBAGE", "POTHOLE", "WATERLOGGING");

    private final AiClient aiClient;
    private final AiAnalysisRepository aiAnalysisRepository;
    private final IncidentRepository incidentRepository;
    private final IncidentStatusHistoryRepository statusHistoryRepository;
    private final IncidentStateMachine stateMachine;
    private final StorageService storageService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;
    private final double confidenceThreshold;

    public AiAnalysisService(AiClient aiClient,
            AiAnalysisRepository aiAnalysisRepository,
            IncidentRepository incidentRepository,
            IncidentStatusHistoryRepository statusHistoryRepository,
            IncidentStateMachine stateMachine,
            StorageService storageService,
            AuditService auditService,
            TransactionTemplate transactionTemplate,
            @Value("${citypulse.ai.confidence-threshold}") double confidenceThreshold) {
        this.aiClient = aiClient;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.incidentRepository = incidentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.stateMachine = stateMachine;
        this.storageService = storageService;
        this.auditService = auditService;
        this.transactionTemplate = transactionTemplate;
        this.confidenceThreshold = confidenceThreshold;
    }

    /**
     * Trigger AI analysis for an incident asynchronously.
     * The incident should already be in SUBMITTED status.
     */
    @Async
    public void triggerAnalysis(UUID incidentId, String imageStorageKey) {
        log.info("[AI-DEBUG] triggerAnalysis ENTERED for incident={} storageKey={}", incidentId, imageStorageKey);
        try {
            // Use TransactionTemplate instead of @Transactional to avoid the
            // self-invocation proxy bypass: @Async calls this method on a new
            // thread, but analyzeIncident() was called as this.analyzeIncident()
            // which skips Spring's @Transactional proxy.
            transactionTemplate.executeWithoutResult(status -> {
                analyzeIncident(incidentId, imageStorageKey);
            });
            log.info("[AI-DEBUG] triggerAnalysis completed successfully for incident={}", incidentId);
        } catch (Exception e) {
            log.error("[AI-DEBUG] Unexpected error in triggerAnalysis for incident={}", incidentId, e);
        }
    }

    void analyzeIncident(UUID incidentId, String imageStorageKey) {
        log.info("[AI-DEBUG] analyzeIncident ENTERED for incident={}", incidentId);
        Incident incident = incidentRepository.findById(incidentId).orElse(null);
        if (incident == null) {
            log.error("[AI-DEBUG] Incident {} not found for AI analysis", incidentId);
            return;
        }

        // Transition to AI_ANALYSIS
        transitionStatus(incident, IncidentStatus.AI_ANALYSIS, null, "AI analysis started");

        try {
            // Read the image from storage
            Resource imageResource = storageService.retrieve(imageStorageKey);
            byte[] imageBytes = imageResource.getInputStream().readAllBytes();
            String filename = imageStorageKey.substring(imageStorageKey.lastIndexOf('/') + 1);

            // Call AI service
            log.info("[AI-DEBUG] Calling ML service for incident={}", incidentId);
            AiAnalysisResponse response = aiClient.analyze(imageBytes, filename);
            log.info("[AI-DEBUG] ML service returned for incident={}: category={}, confidence={}, severity={}, debug_all_present={}",
                    incidentId, response.getCategory(), response.getConfidence(), response.getSeverity(),
                    response.getDebugAll() != null && !response.getDebugAll().isEmpty());

            // If debug_all is provided, use the highest-confidence prediction from debug_all
            if (response.getDebugAll() != null && !response.getDebugAll().isEmpty()) {
                AiDebugPrediction topPrediction = response.getDebugAll().stream()
                        .filter(p -> p != null && p.getCategory() != null && p.getConfidence() != null && VALID_AI_CATEGORIES.contains(p.getCategory()))
                        .max(java.util.Comparator.comparingDouble(AiDebugPrediction::getConfidence))
                        .orElse(null);

                if (topPrediction != null) {
                    response.setCategory(topPrediction.getCategory());
                    response.setConfidence(topPrediction.getConfidence());
                } else {
                    AiDebugPrediction fallbackTop = response.getDebugAll().stream()
                            .filter(p -> p != null && p.getConfidence() != null)
                            .max(java.util.Comparator.comparingDouble(AiDebugPrediction::getConfidence))
                            .orElse(null);
                    if (fallbackTop != null && fallbackTop.getCategory() != null) {
                        response.setCategory(fallbackTop.getCategory());
                        response.setConfidence(fallbackTop.getConfidence());
                    }
                }
            }

            // Validate response
            String validationError = validateAiResponse(response);
            if (validationError != null) {
                log.error("[AI-DEBUG] AI validation failed for incident={}: {}", incidentId, validationError);
                handleFailure(incident, AnalysisStatus.FAILED, "Invalid AI response: " + validationError);
                return;
            }

            // Store successful analysis
            AiAnalysis analysis = new AiAnalysis();
            analysis.setIncident(incident);
            analysis.setModelVersion(response.getModelVersion());
            analysis.setPredictedCategory(response.getCategory());
            analysis.setConfidence(BigDecimal.valueOf(response.getConfidence()));
            analysis.setSeverity(BigDecimal.valueOf(response.getSeverity()));
            analysis.setSeverityLabel(response.getSeverityLabel());
            analysis.setDetectedFeatures(response.getDetectedFeatures());
            analysis.setDebugData(response.getDebugAll());
            analysis.setAnalysisStatus(AnalysisStatus.SUCCESS);
            aiAnalysisRepository.save(analysis);
            log.info("[AI-DEBUG] AiAnalysis SAVED for incident={} status={} confidence={}",
                    incident.getId(), analysis.getAnalysisStatus(), analysis.getConfidence());

            // Update incident with AI data
            IncidentCategory aiCategory = IncidentCategory.valueOf(response.getCategory());
            incident.setAiCategory(aiCategory);
            incident.setCategory(aiCategory); // Initially set from AI, can be overridden by operator
            incident.setSeverity(BigDecimal.valueOf(response.getSeverity()));

            // Evaluate confidence threshold
            if (response.getConfidence() >= confidenceThreshold) {
                transitionStatus(incident, IncidentStatus.AWAITING_REVIEW, null,
                        "AI classification: " + response.getCategory() + " (" +
                                Math.round(response.getConfidence() * 100) + "%)");
            } else {
                transitionStatus(incident, IncidentStatus.MANUAL_REVIEW, null,
                        "Low confidence AI classification: " + response.getCategory() + " (" +
                                Math.round(response.getConfidence() * 100) + "%) - requires manual review");
            }

            incidentRepository.save(incident);

            auditService.log(null, "AI_ANALYSIS_COMPLETE", "INCIDENT", incidentId,
                    null, Map.of(
                            "category", response.getCategory(),
                            "confidence", response.getConfidence(),
                            "severity", response.getSeverity(),
                            "status", incident.getStatus().name()));

        } catch (ResourceAccessException e) {
            log.error("[AI-DEBUG] AI service timeout for incident={}: {}", incidentId, e.getMessage(), e);
            handleFailure(incident, AnalysisStatus.TIMEOUT, "AI service timeout: " + e.getMessage());
        } catch (Exception e) {
            log.error("[AI-DEBUG] AI service error for incident={}: {}", incidentId, e.getMessage(), e);
            handleFailure(incident, AnalysisStatus.FAILED, "AI service error: " + e.getMessage());
        }
    }

    private void handleFailure(Incident incident, AnalysisStatus status, String errorMessage) {
        log.error("[AI-DEBUG] handleFailure for incident={} status={} error={}", incident.getId(), status, errorMessage);
        // Record failed analysis
        AiAnalysis analysis = new AiAnalysis();
        analysis.setIncident(incident);
        analysis.setAnalysisStatus(status);
        analysis.setErrorMessage(errorMessage);
        aiAnalysisRepository.save(analysis);
        log.info("[AI-DEBUG] AiAnalysis SAVED for incident={} status={} confidence={}",
                incident.getId(), analysis.getAnalysisStatus(), analysis.getConfidence());

        // Transition to MANUAL_REVIEW
        transitionStatus(incident, IncidentStatus.MANUAL_REVIEW, null,
                "AI analysis " + status.name().toLowerCase() + ": " + errorMessage);
        incidentRepository.save(incident);

        auditService.log(null, "AI_ANALYSIS_" + status.name(), "INCIDENT", incident.getId(),
                null, Map.of("error", errorMessage));
    }

    private String validateAiResponse(AiAnalysisResponse response) {
        if (response.getCategory() == null)
            return "category is null";
        if (response.getConfidence() == null)
            return "confidence is null";
        if (response.getSeverity() == null)
            return "severity is null";
        if (response.getSeverityLabel() == null)
            return "severity_label is null";
        if (response.getModelVersion() == null)
            return "model_version is null";

        if (response.getConfidence() < 0.0 || response.getConfidence() > 1.0) {
            return "confidence out of range: " + response.getConfidence();
        }
        if (response.getSeverity() < 0.0 || response.getSeverity() > 10.0) {
            return "severity out of range: " + response.getSeverity();
        }
        if (!VALID_AI_CATEGORIES.contains(response.getCategory())) {
            return "unrecognized category: " + response.getCategory();
        }

        return null; // valid
    }

    private void transitionStatus(Incident incident, IncidentStatus newStatus,
            UUID actorId, String remarks) {
        IncidentStatus oldStatus = incident.getStatus();
        stateMachine.validateTransition(oldStatus, newStatus);
        incident.setStatus(newStatus);

        IncidentStatusHistory history = new IncidentStatusHistory(
                incident, oldStatus, newStatus, null, remarks);
        statusHistoryRepository.save(history);
        log.info("[AI-DEBUG] Incident status UPDATED for incident={} status={}", incident.getId(), newStatus);
    }
}
