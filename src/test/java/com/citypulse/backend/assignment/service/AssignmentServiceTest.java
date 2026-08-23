package com.citypulse.backend.assignment.service;

import com.citypulse.backend.assignment.dto.AssignmentRequest;
import com.citypulse.backend.assignment.entity.Assignment;
import com.citypulse.backend.assignment.entity.Department;
import com.citypulse.backend.assignment.entity.Division;
import com.citypulse.backend.assignment.entity.Team;
import com.citypulse.backend.assignment.repository.AssignmentRepository;
import com.citypulse.backend.assignment.repository.DepartmentRepository;
import com.citypulse.backend.assignment.repository.DivisionRepository;
import com.citypulse.backend.assignment.repository.TeamRepository;
import com.citypulse.backend.audit.service.AuditService;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.entity.UserRole;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.ResourceNotFoundException;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.incident.entity.IncidentCategory;
import com.citypulse.backend.incident.entity.IncidentStatus;
import com.citypulse.backend.incident.repository.IncidentRepository;
import com.citypulse.backend.incident.service.IncidentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    @Mock private AssignmentRepository assignmentRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private DivisionRepository divisionRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private IncidentRepository incidentRepository;
    @Mock private UserRepository userRepository;
    @Mock private IncidentService incidentService;
    @Mock private AuditService auditService;

    private AssignmentService assignmentService;

    private final UUID deptId = UUID.fromString("11111111-1111-1111-1111-111111111101");
    private final UUID divId = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private final UUID teamId = UUID.fromString("33333333-3333-3333-3333-333333333302");
    private final UUID incidentId = UUID.randomUUID();
    private final UUID operatorId = UUID.randomUUID();

    private Department department;
    private Division division;
    private Team team;
    private User operator;
    private Incident incident;

    @BeforeEach
    void setUp() {
        assignmentService = new AssignmentService(
                assignmentRepository,
                departmentRepository,
                divisionRepository,
                teamRepository,
                incidentRepository,
                userRepository,
                incidentService,
                auditService
        );

        department = new Department();
        department.setName("Road Maintenance");
        setEntityId(department, deptId);

        division = new Division();
        division.setName("South Zone");
        division.setDepartment(department);
        division.setZone("South");
        setEntityId(division, divId);

        team = new Team();
        team.setName("Road Maintenance Team B (South Zone)");
        team.setDivision(division);
        setEntityId(team, teamId);

        operator = new User("Operator Jane", "operator@citypulse.com", "+1000000001", "hash", UserRole.OPERATOR);
        operator.setId(operatorId);

        incident = new Incident();
        incident.setId(incidentId);
        incident.setIncidentNumber("CP-2026-000042");
        incident.setStatus(IncidentStatus.AWAITING_REVIEW);
        incident.setCategory(IncidentCategory.POTHOLE);
    }

    private void setEntityId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void shouldAssignIncidentToTeamWithValidCanonicalUuids() {
        AssignmentRequest request = new AssignmentRequest(deptId, divId, teamId, "Dispatching Team B for urgent repair");

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(departmentRepository.findById(deptId)).thenReturn(Optional.of(department));
        when(divisionRepository.findById(divId)).thenReturn(Optional.of(division));
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(userRepository.findById(operatorId)).thenReturn(Optional.of(operator));
        when(assignmentRepository.findByIncidentIdAndActiveTrue(incidentId)).thenReturn(Optional.empty());
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(i -> {
            Assignment a = i.getArgument(0);
            setEntityId(a, UUID.randomUUID());
            return a;
        });

        Map<String, Object> response = assignmentService.assignIncident(incidentId, operatorId, request);

        assertEquals(incidentId, response.get("incidentId"));
        assertEquals("ASSIGNED", response.get("status"));

        @SuppressWarnings("unchecked")
        Map<String, Object> assignmentData = (Map<String, Object>) response.get("assignment");
        assertNotNull(assignmentData);
        assertEquals("Dispatching Team B for urgent repair", assignmentData.get("notes"));
        assertEquals("Operator Jane", assignmentData.get("assignedBy"));

        @SuppressWarnings("unchecked")
        Map<String, Object> teamData = (Map<String, Object>) assignmentData.get("team");
        assertEquals(teamId, teamData.get("id"));
        assertEquals("Road Maintenance Team B (South Zone)", teamData.get("name"));

        // Verify status transition
        verify(incidentService).transitionStatus(eq(incident), eq(IncidentStatus.ASSIGNED), eq(operatorId), anyString());
        verify(incidentRepository).save(incident);

        // Verify audit log
        verify(auditService).log(eq(operatorId), eq("INCIDENT_ASSIGNED"), eq("INCIDENT"), eq(incidentId), isNull(), any());
    }

    @Test
    void shouldDeactivatePreviousAssignmentOnReassignment() {
        AssignmentRequest request = new AssignmentRequest(deptId, divId, teamId, "Reassigned");

        Assignment oldAssignment = new Assignment();
        oldAssignment.setActive(true);

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(departmentRepository.findById(deptId)).thenReturn(Optional.of(department));
        when(divisionRepository.findById(divId)).thenReturn(Optional.of(division));
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(userRepository.findById(operatorId)).thenReturn(Optional.of(operator));
        when(assignmentRepository.findByIncidentIdAndActiveTrue(incidentId)).thenReturn(Optional.of(oldAssignment));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(i -> {
            Assignment a = i.getArgument(0);
            if (a.getId() == null) {
                setEntityId(a, UUID.randomUUID());
            }
            return a;
        });

        assignmentService.assignIncident(incidentId, operatorId, request);

        assertFalse(oldAssignment.isActive());
        verify(assignmentRepository, atLeast(2)).save(any(Assignment.class));
    }

    @Test
    void shouldRejectInvalidDivisionDepartmentHierarchy() {
        Department otherDept = new Department();
        setEntityId(otherDept, UUID.randomUUID());

        Division mismatchedDiv = new Division();
        mismatchedDiv.setDepartment(otherDept); // belongs to otherDept, not deptId
        setEntityId(mismatchedDiv, divId);

        AssignmentRequest request = new AssignmentRequest(deptId, divId, teamId, "Notes");

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(departmentRepository.findById(deptId)).thenReturn(Optional.of(department));
        when(divisionRepository.findById(divId)).thenReturn(Optional.of(mismatchedDiv));
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> assignmentService.assignIncident(incidentId, operatorId, request));

        assertTrue(ex.getMessage().contains("Division does not belong to the specified department"));
    }

    @Test
    void shouldRejectInvalidTeamDivisionHierarchy() {
        Division otherDiv = new Division();
        otherDiv.setDepartment(department);
        setEntityId(otherDiv, UUID.randomUUID());

        Team mismatchedTeam = new Team();
        mismatchedTeam.setDivision(otherDiv); // belongs to otherDiv, not divId
        setEntityId(mismatchedTeam, teamId);

        AssignmentRequest request = new AssignmentRequest(deptId, divId, teamId, "Notes");

        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(incident));
        when(departmentRepository.findById(deptId)).thenReturn(Optional.of(department));
        when(divisionRepository.findById(divId)).thenReturn(Optional.of(division));
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(mismatchedTeam));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> assignmentService.assignIncident(incidentId, operatorId, request));

        assertTrue(ex.getMessage().contains("Team does not belong to the specified division"));
    }

    @Test
    void shouldGetDepartmentsLookup() {
        when(departmentRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(department));

        var depts = assignmentService.getDepartments();
        assertEquals(1, depts.size());
        assertEquals(deptId, depts.get(0).get("id"));
        assertEquals("Road Maintenance", depts.get(0).get("name"));
    }

    @Test
    void shouldGetDivisionsLookup() {
        when(divisionRepository.findByDepartmentIdAndActiveTrueOrderByNameAsc(deptId)).thenReturn(List.of(division));

        var divs = assignmentService.getDivisions(deptId);
        assertEquals(1, divs.size());
        assertEquals(divId, divs.get(0).get("id"));
        assertEquals("South Zone", divs.get(0).get("name"));
    }

    @Test
    void shouldGetTeamsLookup() {
        when(teamRepository.findByDivisionIdAndActiveTrueOrderByNameAsc(divId)).thenReturn(List.of(team));

        var teams = assignmentService.getTeams(divId);
        assertEquals(1, teams.size());
        assertEquals(teamId, teams.get(0).get("id"));
        assertEquals("Road Maintenance Team B (South Zone)", teams.get(0).get("name"));
    }
}
