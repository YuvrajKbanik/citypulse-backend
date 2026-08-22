package com.citypulse.backend.resolution.repository;

import com.citypulse.backend.resolution.entity.ResolutionEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ResolutionEvidenceRepository extends JpaRepository<ResolutionEvidence, UUID> {}
