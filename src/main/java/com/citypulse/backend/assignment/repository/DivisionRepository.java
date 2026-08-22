package com.citypulse.backend.assignment.repository;

import com.citypulse.backend.assignment.entity.Division;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DivisionRepository extends JpaRepository<Division, UUID> {
    List<Division> findByDepartmentIdAndActiveTrueOrderByNameAsc(UUID departmentId);
}
