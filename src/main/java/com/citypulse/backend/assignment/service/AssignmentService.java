package com.citypulse.backend.assignment.service;

import com.citypulse.backend.assignment.dto.AssignmentRequest;
import com.citypulse.backend.assignment.entity.*;
import com.citypulse.backend.assignment.repository.*;
import com.citypulse.backend.audit.service.AuditService;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.ResourceNotFoundException;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.repository.IncidentRepository;
import com.citypulse.backend.incident.service.IncidentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final DepartmentRepository departmentRepository;
    private final DivisionRepository divisionRepository;
    private final TeamRepository teamRepository;
    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final IncidentService incidentService;
    private final AuditService auditService;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             DepartmentRepository departmentRepository,
                             DivisionRepository divisionRepository,
                             TeamRepository teamRepository,
                             IncidentRepository incidentRepository,
                             UserRepository userRepository,
                             IncidentService incidentService,
                             AuditService auditService) {
        this.assignmentRepository = assignmentRepository;
        this.departmentRepository = departmentRepository;
        this.divisionRepository = divisionRepository;
        this.teamRepository = teamRepository;
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.incidentService = incidentService;
        this.auditService = auditService;
    }

    @Transactional
    public Map<String, Object> assignIncident(UUID incidentId, UUID operatorId, AssignmentRequest request) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", incidentId));

        Department dept = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", request.departmentId()));

        Division div = divisionRepository.findById(request.divisionId())
                .orElseThrow(() -> new ResourceNotFoundException("Division", request.divisionId()));

        Team team = teamRepository.findById(request.teamId())
                .orElseThrow(() -> new ResourceNotFoundException("Team", request.teamId()));

        // Validate hierarchy: division belongs to department, team belongs to division
        if (!div.getDepartment().getId().equals(dept.getId())) {
            throw new IllegalArgumentException("Division does not belong to the specified department");
        }
        if (!team.getDivision().getId().equals(div.getId())) {
            throw new IllegalArgumentException("Team does not belong to the specified division");
        }

        // Deactivate previous assignment if exists
        assignmentRepository.findByIncidentIdAndActiveTrue(incidentId)
                .ifPresent(a -> { a.setActive(false); assignmentRepository.save(a); });

        var operator = userRepository.findById(operatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", operatorId));

        // Create new assignment
        Assignment assignment = new Assignment();
        assignment.setIncident(incident);
        assignment.setDepartment(dept);
        assignment.setDivision(div);
        assignment.setTeam(team);
        assignment.setAssignedBy(operator);
        assignment.setNotes(request.notes());
        assignmentRepository.save(assignment);

        // Transition to ASSIGNED
        incidentService.transitionStatus(incident, IncidentStatus.ASSIGNED, operatorId,
                "Assigned to " + dept.getName() + " > " + div.getName() + " > " + team.getName());
        incidentRepository.save(incident);

        auditService.log(operatorId, "INCIDENT_ASSIGNED", "INCIDENT", incidentId,
                null, Map.of(
                        "departmentId", request.departmentId().toString(),
                        "divisionId", request.divisionId().toString(),
                        "teamId", request.teamId().toString()
                ));

        return Map.of(
                "incidentId", incidentId,
                "status", "ASSIGNED",
                "assignment", Map.of(
                        "assignmentId", assignment.getId(),
                        "department", Map.of("id", dept.getId(), "name", dept.getName()),
                        "division", Map.of("id", div.getId(), "name", div.getName()),
                        "team", Map.of("id", team.getId(), "name", team.getName()),
                        "assignedBy", operator.getName(),
                        "assignedAt", assignment.getAssignedAt(),
                        "notes", request.notes() != null ? request.notes() : ""
                )
        );
    }

    public List<Map<String, Object>> getDepartments() {
        return departmentRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(d -> Map.<String, Object>of("id", d.getId(), "name", d.getName(), "active", d.isActive()))
                .toList();
    }

    public List<Map<String, Object>> getDivisions(UUID departmentId) {
        return divisionRepository.findByDepartmentIdAndActiveTrueOrderByNameAsc(departmentId).stream()
                .map(d -> {
                    Map<String, Object> map = new java.util.HashMap<>();
                    map.put("id", d.getId());
                    map.put("name", d.getName());
                    map.put("zone", d.getZone());
                    map.put("active", d.isActive());
                    return map;
                })
                .toList();
    }

    public List<Map<String, Object>> getTeams(UUID divisionId) {
        return teamRepository.findByDivisionIdAndActiveTrueOrderByNameAsc(divisionId).stream()
                .map(t -> Map.<String, Object>of("id", t.getId(), "name", t.getName(), "active", t.isActive()))
                .toList();
    }
}
