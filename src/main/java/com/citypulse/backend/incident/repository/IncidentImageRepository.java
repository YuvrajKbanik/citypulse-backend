package com.citypulse.backend.incident.repository;

import com.citypulse.backend.incident.entity.IncidentImage;
import com.citypulse.backend.incident.entity.ImageType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentImageRepository extends JpaRepository<IncidentImage, UUID> {
    List<IncidentImage> findByIncidentId(UUID incidentId);
    Optional<IncidentImage> findByIncidentIdAndImageType(UUID incidentId, ImageType imageType);
}
