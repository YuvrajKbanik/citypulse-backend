package com.citypulse.backend.resolution.service;

import com.citypulse.backend.audit.service.AuditService;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.ResourceNotFoundException;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.repository.IncidentRepository;
import com.citypulse.backend.incident.service.IncidentService;
import com.citypulse.backend.resolution.entity.ResolutionEvidence;
import com.citypulse.backend.resolution.repository.ResolutionEvidenceRepository;
import com.citypulse.backend.storage.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ResolutionService {

    private final IncidentRepository incidentRepository;
    private final ResolutionEvidenceRepository resolutionEvidenceRepository;
    private final UserRepository userRepository;
    private final IncidentService incidentService;
    private final StorageService storageService;
    private final AuditService auditService;

    public ResolutionService(IncidentRepository incidentRepository,
                             ResolutionEvidenceRepository resolutionEvidenceRepository,
                             UserRepository userRepository,
                             IncidentService incidentService,
                             StorageService storageService,
                             AuditService auditService) {
        this.incidentRepository = incidentRepository;
        this.resolutionEvidenceRepository = resolutionEvidenceRepository;
        this.userRepository = userRepository;
        this.incidentService = incidentService;
        this.storageService = storageService;
        this.auditService = auditService;
    }

    @Transactional
    public Map<String, Object> startWork(UUID incidentId, UUID officerId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        incidentService.transitionStatus(incident, IncidentStatus.IN_PROGRESS, officerId,
                "Work started by field officer");
        incidentRepository.save(incident);

        auditService.log(officerId, "STATUS_CHANGE", "INCIDENT", incidentId,
                Map.of("status", "ASSIGNED"), Map.of("status", "IN_PROGRESS"));

        return Map.of(
                "incidentId", incidentId,
                "status", "IN_PROGRESS",
                "startedAt", Instant.now()
        );
    }

    @Transactional
    public Map<String, Object> resolveIncident(UUID incidentId, UUID officerId,
                                                MultipartFile image, String description) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        var officer = userRepository.findById(officerId)
                .orElseThrow(() -> new ResourceNotFoundException("User", officerId));

        // Store resolution evidence
        ResolutionEvidence evidence = new ResolutionEvidence();
        evidence.setIncident(incident);
        evidence.setOfficer(officer);
        evidence.setDescription(description);

        if (image != null && !image.isEmpty()) {
            String storageKey = storageService.store(image,
                    "incidents/" + incidentId + "/resolution");
            evidence.setImageStorageKey(storageKey);
        }

        resolutionEvidenceRepository.save(evidence);

        // Transition: IN_PROGRESS -> RESOLVED -> CITIZEN_VERIFICATION
        incidentService.transitionStatus(incident, IncidentStatus.RESOLVED, officerId,
                "Resolved by field officer");
        incidentService.transitionStatus(incident, IncidentStatus.CITIZEN_VERIFICATION, null,
                "Awaiting citizen verification");
        incidentRepository.save(incident);

        auditService.log(officerId, "RESOLUTION_SUBMITTED", "INCIDENT", incidentId,
                null, Map.of("hasImage", image != null && !image.isEmpty()));

        return Map.of(
                "incidentId", incidentId,
                "status", "CITIZEN_VERIFICATION",
                "resolvedAt", Instant.now()
        );
    }
}
