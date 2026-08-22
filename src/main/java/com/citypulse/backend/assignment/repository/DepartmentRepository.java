package com.citypulse.backend.assignment.repository;

import com.citypulse.backend.assignment.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    List<Department> findByActiveTrueOrderByNameAsc();
}
