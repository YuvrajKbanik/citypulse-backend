package com.citypulse.backend.assignment.repository;

import com.citypulse.backend.assignment.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TeamRepository extends JpaRepository<Team, UUID> {
    List<Team> findByDivisionIdAndActiveTrueOrderByNameAsc(UUID divisionId);
}
