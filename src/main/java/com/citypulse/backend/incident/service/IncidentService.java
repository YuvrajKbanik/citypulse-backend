package com.citypulse.backend.incident.service;

import com.citypulse.backend.ai.entity.AiAnalysis;
import com.citypulse.backend.ai.repository.AiAnalysisRepository;
import com.citypulse.backend.ai.service.AiAnalysisService;
import com.citypulse.backend.audit.service.AuditService;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.*;
import com.citypulse.backend.incident.dto.*;
import com.citypulse.backend.incident.entity.*;
import com.citypulse.backend.incident.repository.*;
import com.citypulse.backend.incident.statemachine.IncidentStateMachine;
import com.citypulse.backend.storage.service.StorageService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Year;
import java.util.*;

@Service
public class IncidentService {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);
    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final IncidentRepository incidentRepository;
    private final IncidentImageRepository incidentImageRepository;
    private final IncidentStatusHistoryRepository statusHistoryRepository;
    private final AiAnalysisRepository aiAnalysisRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final AiAnalysisService aiAnalysisService;
    private final IncidentStateMachine stateMachine;
    private final AuditService auditService;
    private final GeometryFactory geometryFactory;

    public IncidentService(IncidentRepository incidentRepository,
            IncidentImageRepository incidentImageRepository,
            IncidentStatusHistoryRepository statusHistoryRepository,
            AiAnalysisRepository aiAnalysisRepository,
            UserRepository userRepository,
            StorageService storageService,
            AiAnalysisService aiAnalysisService,
            IncidentStateMachine stateMachine,
            AuditService auditService) {
        this.incidentRepository = incidentRepository;
        this.incidentImageRepository = incidentImageRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.aiAnalysisService = aiAnalysisService;
        this.stateMachine = stateMachine;
        this.auditService = auditService;
        this.geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
    }

    @Transactional
    public IncidentResponse createIncident(UUID citizenId, MultipartFile image,
            double latitude, double longitude,
            BigDecimal accuracy, String description,
            String citizenCategory) {
        // Validate image
        validateImage(image);

        // Validate coordinates
        if (latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }
        if (longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }

        User citizen = userRepository.findById(citizenId)
                .orElseThrow(() -> new ResourceNotFoundException("User", citizenId));

        // Generate incident number: CP-{year}-{sequence}
        String prefix = "CP-" + Year.now().getValue() + "-";
        int nextSeq = incidentRepository.findMaxSequenceByPrefix(prefix + "%") + 1;
        String incidentNumber = prefix + String.format("%06d", nextSeq);

        // Create PostGIS point (note: JTS uses x=longitude, y=latitude)
        Point location = geometryFactory.createPoint(new Coordinate(longitude, latitude));

        // Create incident
        Incident incident = new Incident();
        incident.setIncidentNumber(incidentNumber);
        incident.setCitizen(citizen);
        incident.setDescription(description);
        incident.setStatus(IncidentStatus.SUBMITTED);
        incident.setLocation(location);
        incident.setLocationAccuracy(accuracy);
        incident = incidentRepository.save(incident);
        log.info("[AI-DEBUG] Incident SAVED id={} status={}", incident.getId(), incident.getStatus());

        // Record initial status
        statusHistoryRepository.save(new IncidentStatusHistory(
                incident, null, IncidentStatus.SUBMITTED, citizen, "Incident submitted by citizen"));

        // Store image
        String storageKey = storageService.store(image, "incidents/" + incident.getId() + "/primary");

        // Save image metadata
        IncidentImage incidentImage = new IncidentImage();
        incidentImage.setIncident(incident);
        incidentImage.setStorageKey(storageKey);
        incidentImage.setOriginalFilename(image.getOriginalFilename());
        incidentImage.setMimeType(image.getContentType());
        incidentImage.setFileSizeBytes(image.getSize());
        incidentImage.setImageType(ImageType.PRIMARY);
        incidentImage.setUploadedBy(citizen);
        incidentImageRepository.save(incidentImage);

        // Audit
        auditService.log(citizenId, "INCIDENT_CREATED", "INCIDENT", incident.getId(),
                null, Map.of("incidentNumber", incidentNumber));

        // Trigger AI analysis asynchronously after the transaction commits,
        // so the incident row is visible to the async thread's own transaction.
        final UUID savedIncidentId = incident.getId();
        final String savedStorageKey = storageKey;
        log.info("[AI-DEBUG] Registering afterCommit AI analysis for incident={}", savedIncidentId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                log.info("[AI-DEBUG] afterCommit fired for incident={}", savedIncidentId);
                aiAnalysisService.triggerAnalysis(savedIncidentId, savedStorageKey);
            }
        });

        return new IncidentResponse(
                incident.getId(),
                incident.getIncidentNumber(),
                incident.getStatus().name(),
                incident.getCategory() != null ? incident.getCategory().name() : null,
                incident.getDescription(),
                latitude,
                longitude,
                "/api/v1/images/" + storageKey,
                incident.getCreatedAt());
    }

    public Page<IncidentListItem> getCitizenIncidents(UUID citizenId, IncidentStatus status, Pageable pageable) {
        Page<Incident> page;
        if (status != null) {
            page = incidentRepository.findByCitizenIdAndStatusOrderByCreatedAtDesc(citizenId, status, pageable);
        } else {
            page = incidentRepository.findByCitizenIdOrderByCreatedAtDesc(citizenId, pageable);
        }
        return page.map(this::toListItem);
    }

    public Page<IncidentListItem> getAdminIncidents(Pageable pageable) {
        return incidentRepository.findAll(pageable).map(i -> {
            String primaryImageUrl = getPrimaryImageUrl(i.getId());
            AiAnalysis ai = aiAnalysisRepository.findByIncidentId(i.getId()).orElse(null);
            return new IncidentListItem(
                    i.getId(),
                    i.getIncidentNumber(),
                    i.getCategory() != null ? i.getCategory().name() : null,
                    i.getStatus().name(),
                    i.getPriority() != null ? i.getPriority().name() : null,
                    primaryImageUrl,
                    i.getLocation().getY(),
                    i.getLocation().getX(),
                    i.getCreatedAt(),
                    i.getUpdatedAt());
        });
    }

    @Transactional(readOnly = true)
    public IncidentDetailResponse getIncidentDetail(UUID incidentId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));
        return buildDetailResponse(incident);
    }

    public void verifyOwnership(UUID incidentId, UUID citizenId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));
        if (!incident.getCitizen().getId().equals(citizenId)) {
            throw new AccessDeniedException("You can only access your own incidents");
        }
    }

    @Transactional
    public Map<String, Object> overrideCategory(UUID incidentId, UUID operatorId,
            String newCategoryStr, String reason) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        IncidentCategory newCategory;
        try {
            newCategory = IncidentCategory.valueOf(newCategoryStr);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid category: " + newCategoryStr);
        }

        String previousCategory = incident.getCategory() != null ? incident.getCategory().name() : null;
        incident.setCategory(newCategory);
        incidentRepository.save(incident);

        User operator = userRepository.findById(operatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", operatorId));

        auditService.log(operatorId, "CATEGORY_OVERRIDE", "INCIDENT", incidentId,
                Map.of("category", previousCategory != null ? previousCategory : "null"),
                Map.of("category", newCategoryStr, "reason", reason != null ? reason : ""));

        // If incident is in MANUAL_REVIEW, transition to AWAITING_REVIEW
        if (incident.getStatus() == IncidentStatus.MANUAL_REVIEW) {
            transitionStatus(incident, IncidentStatus.AWAITING_REVIEW, operatorId,
                    "Category corrected by operator: " + newCategoryStr);
        }

        return Map.of(
                "incidentId", incidentId,
                "category", newCategoryStr,
                "previousCategory", previousCategory != null ? previousCategory : "null",
                "overriddenBy", operator.getName(),
                "overriddenAt", java.time.Instant.now());
    }

    @Transactional
    public Map<String, Object> overridePriority(UUID incidentId, UUID operatorId,
            String newPriorityStr, String reason) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        Priority newPriority;
        try {
            newPriority = Priority.valueOf(newPriorityStr);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid priority: " + newPriorityStr);
        }

        String previousPriority = incident.getPriority() != null ? incident.getPriority().name() : null;
        incident.setPriority(newPriority);
        incidentRepository.save(incident);

        User operator = userRepository.findById(operatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", operatorId));

        auditService.log(operatorId, "PRIORITY_CHANGE", "INCIDENT", incidentId,
                Map.of("priority", previousPriority != null ? previousPriority : "null"),
                Map.of("priority", newPriorityStr, "reason", reason != null ? reason : ""));

        return Map.of(
                "incidentId", incidentId,
                "priority", newPriorityStr,
                "previousPriority", previousPriority != null ? previousPriority : "null",
                "severity", incident.getSeverity() != null ? incident.getSeverity() : 0,
                "overriddenBy", operator.getName(),
                "overriddenAt", java.time.Instant.now());
    }

    @Transactional
    public Map<String, Object> verifyIncident(UUID incidentId, UUID citizenId, String outcome) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        if (!incident.getCitizen().getId().equals(citizenId)) {
            throw new AccessDeniedException("You can only verify your own incidents");
        }

        if ("CONFIRMED".equals(outcome)) {
            transitionStatus(incident, IncidentStatus.CLOSED, citizenId, "Resolution confirmed by citizen");
        } else if ("REJECTED".equals(outcome)) {
            transitionStatus(incident, IncidentStatus.REOPENED, citizenId, "Resolution rejected by citizen");
        }

        incidentRepository.save(incident);

        auditService.log(citizenId,
                "CONFIRMED".equals(outcome) ? "INCIDENT_CLOSED" : "INCIDENT_REOPENED",
                "INCIDENT", incidentId, null,
                Map.of("outcome", outcome));

        return Map.of(
                "incidentId", incidentId,
                "status", incident.getStatus().name(),
                "verifiedAt", java.time.Instant.now());
    }

    @Transactional
    public Map<String, Object> reopenIncident(UUID incidentId, UUID citizenId, String reason) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        if (!incident.getCitizen().getId().equals(citizenId)) {
            throw new AccessDeniedException("You can only reopen your own incidents");
        }

        transitionStatus(incident, IncidentStatus.REOPENED, citizenId,
                "Reopened by citizen: " + (reason != null ? reason : ""));
        incidentRepository.save(incident);

        auditService.log(citizenId, "INCIDENT_REOPENED", "INCIDENT", incidentId,
                Map.of("status", "CITIZEN_VERIFICATION"),
                Map.of("status", "REOPENED", "reason", reason != null ? reason : ""));

        return Map.of(
                "incidentId", incidentId,
                "status", "REOPENED",
                "reopenedAt", java.time.Instant.now());
    }

    @Transactional
    public void transitionStatus(Incident incident, IncidentStatus newStatus,
            UUID actorId, String remarks) {
        IncidentStatus oldStatus = incident.getStatus();
        stateMachine.validateTransition(oldStatus, newStatus);
        incident.setStatus(newStatus);

        User actor = actorId != null ? userRepository.getReferenceById(actorId) : null;
        statusHistoryRepository.save(new IncidentStatusHistory(incident, oldStatus, newStatus, actor, remarks));
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new InvalidImageException("VALIDATION_ERROR", "Image is required");
        }
        if (image.getSize() > MAX_IMAGE_SIZE) {
            throw new InvalidImageException("IMAGE_TOO_LARGE", "Image size exceeds maximum of 10MB");
        }
        String contentType = image.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new InvalidImageException("INVALID_IMAGE_FORMAT",
                    "Only JPEG, PNG, and WebP images are accepted. Received: " + contentType);
        }
    }

    private IncidentListItem toListItem(Incident i) {
        String primaryImageUrl = getPrimaryImageUrl(i.getId());
        return new IncidentListItem(
                i.getId(),
                i.getIncidentNumber(),
                i.getCategory() != null ? i.getCategory().name() : null,
                i.getStatus().name(),
                i.getPriority() != null ? i.getPriority().name() : null,
                primaryImageUrl,
                i.getLocation().getY(),
                i.getLocation().getX(),
                i.getCreatedAt(),
                i.getUpdatedAt());
    }

    private String getPrimaryImageUrl(UUID incidentId) {
        return incidentImageRepository.findByIncidentIdAndImageType(incidentId, ImageType.PRIMARY)
                .map(img -> "/api/v1/images/" + img.getStorageKey())
                .orElse(null);
    }

    private IncidentDetailResponse buildDetailResponse(Incident incident) {
        String primaryImageUrl = getPrimaryImageUrl(incident.getId());
        AiAnalysis ai = aiAnalysisRepository.findByIncidentId(incident.getId()).orElse(null);
        List<IncidentStatusHistory> history = statusHistoryRepository
                .findByIncidentIdOrderByCreatedAtAsc(incident.getId());

        IncidentDetailResponse.AiAnalysisDto aiDto = null;
        if (ai != null && ai.getAnalysisStatus() == com.citypulse.backend.ai.entity.AnalysisStatus.SUCCESS) {
            aiDto = new IncidentDetailResponse.AiAnalysisDto(
                    ai.getPredictedCategory(),
                    ai.getConfidence() != null ? ai.getConfidence().doubleValue() : null,
                    ai.getSeverity() != null ? ai.getSeverity().doubleValue() : null,
                    ai.getSeverityLabel(),
                    ai.getDetectedFeatures(),
                    ai.getModelVersion(),
                    ai.getAnalysisStatus().name(),
                    ai.getCreatedAt());
        }

        List<TimelineEntry> timeline = history.stream()
                .map(h -> new TimelineEntry(
                        h.getNewStatus().name(),
                        h.getCreatedAt(),
                        h.getChangedBy() != null ? h.getChangedBy().getName() : "System",
                        h.getRemarks()))
                .toList();

        return new IncidentDetailResponse(
                incident.getId(),
                incident.getIncidentNumber(),
                incident.getCategory() != null ? incident.getCategory().name() : null,
                incident.getStatus().name(),
                incident.getPriority() != null ? incident.getPriority().name() : null,
                incident.getSeverity() != null ? incident.getSeverity().doubleValue() : null,
                incident.getDescription(),
                incident.getLocation().getY(),
                incident.getLocation().getX(),
                incident.getLocationAccuracy() != null ? incident.getLocationAccuracy().doubleValue() : null,
                primaryImageUrl,
                List.of(),
                incident.getCreatedAt(),
                incident.getUpdatedAt(),
                aiDto,
                null, // assignment populated separately
                timeline);
    }
}
