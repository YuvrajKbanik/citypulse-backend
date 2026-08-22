package com.citypulse.backend.incident.statemachine;

import com.citypulse.backend.common.exception.InvalidStateTransitionException;
import com.citypulse.backend.incident.entity.IncidentStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import static com.citypulse.backend.incident.entity.IncidentStatus.*;

/**
 * Validates incident status transitions per the documented state machine
 * (backend-architecture.md section 6.3).
 */
@Component
public class IncidentStateMachine {

    private static final Map<IncidentStatus, Set<IncidentStatus>> VALID_TRANSITIONS = Map.ofEntries(
            Map.entry(SUBMITTED,              Set.of(AI_ANALYSIS)),
            Map.entry(AI_ANALYSIS,            Set.of(AWAITING_REVIEW, MANUAL_REVIEW)),
            Map.entry(AWAITING_REVIEW,        Set.of(ASSIGNED)),
            Map.entry(MANUAL_REVIEW,          Set.of(AWAITING_REVIEW, ASSIGNED)),
            Map.entry(ASSIGNED,               Set.of(IN_PROGRESS)),
            Map.entry(IN_PROGRESS,            Set.of(RESOLVED)),
            Map.entry(RESOLVED,               Set.of(CITIZEN_VERIFICATION)),
            Map.entry(CITIZEN_VERIFICATION,   Set.of(CLOSED, REOPENED)),
            Map.entry(CLOSED,                 Set.of()),
            Map.entry(REOPENED,               Set.of(ASSIGNED))
    );

    public boolean canTransition(IncidentStatus from, IncidentStatus to) {
        return VALID_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void validateTransition(IncidentStatus from, IncidentStatus to) {
        if (!canTransition(from, to)) {
            throw new InvalidStateTransitionException(from.name(), to.name());
        }
    }
}
