package com.citypulse.backend.incident.repository;

import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID>, JpaSpecificationExecutor<Incident> {

    Page<Incident> findByCitizenIdOrderByCreatedAtDesc(UUID citizenId, Pageable pageable);

    Page<Incident> findByCitizenIdAndStatusOrderByCreatedAtDesc(UUID citizenId, IncidentStatus status, Pageable pageable);

    @Query("SELECT COALESCE(MAX(CAST(SUBSTRING(i.incidentNumber, 9) AS int)), 0) FROM Incident i WHERE i.incidentNumber LIKE :prefix")
    int findMaxSequenceByPrefix(String prefix);

    long countByStatus(IncidentStatus status);

    long countByStatusIn(java.util.Collection<IncidentStatus> statuses);

    @Query("SELECT i.category, COUNT(i) FROM Incident i WHERE i.category IS NOT NULL GROUP BY i.category")
    java.util.List<Object[]> countByCategory();

    @Query("SELECT i.priority, COUNT(i) FROM Incident i WHERE i.priority IS NOT NULL GROUP BY i.priority")
    java.util.List<Object[]> countByPriority();
}
