package com.citypulse.backend.assignment.repository;

import com.citypulse.backend.assignment.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {
    Optional<Assignment> findByIncidentIdAndActiveTrue(UUID incidentId);
}
