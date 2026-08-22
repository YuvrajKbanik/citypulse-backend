package com.citypulse.backend.incident.statemachine;

import com.citypulse.backend.common.exception.InvalidStateTransitionException;
import com.citypulse.backend.incident.entity.IncidentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static com.citypulse.backend.incident.entity.IncidentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class IncidentStateMachineTest {

    private IncidentStateMachine stateMachine;

    @BeforeEach
    void setUp() {
        stateMachine = new IncidentStateMachine();
    }

    static Stream<Arguments> validTransitions() {
        return Stream.of(
                Arguments.of(SUBMITTED, AI_ANALYSIS),
                Arguments.of(AI_ANALYSIS, AWAITING_REVIEW),
                Arguments.of(AI_ANALYSIS, MANUAL_REVIEW),
                Arguments.of(AWAITING_REVIEW, ASSIGNED),
                Arguments.of(MANUAL_REVIEW, AWAITING_REVIEW),
                Arguments.of(MANUAL_REVIEW, ASSIGNED),
                Arguments.of(ASSIGNED, IN_PROGRESS),
                Arguments.of(IN_PROGRESS, RESOLVED),
                Arguments.of(RESOLVED, CITIZEN_VERIFICATION),
                Arguments.of(CITIZEN_VERIFICATION, CLOSED),
                Arguments.of(CITIZEN_VERIFICATION, REOPENED),
                Arguments.of(REOPENED, ASSIGNED)
        );
    }

    @ParameterizedTest
    @MethodSource("validTransitions")
    void shouldAllowValidTransitions(IncidentStatus from, IncidentStatus to) {
        assertTrue(stateMachine.canTransition(from, to));
        assertDoesNotThrow(() -> stateMachine.validateTransition(from, to));
    }

    static Stream<Arguments> invalidTransitions() {
        return Stream.of(
                Arguments.of(SUBMITTED, AWAITING_REVIEW),
                Arguments.of(SUBMITTED, ASSIGNED),
                Arguments.of(SUBMITTED, CLOSED),
                Arguments.of(AI_ANALYSIS, ASSIGNED),
                Arguments.of(AI_ANALYSIS, SUBMITTED),
                Arguments.of(AWAITING_REVIEW, MANUAL_REVIEW),
                Arguments.of(AWAITING_REVIEW, IN_PROGRESS),
                Arguments.of(ASSIGNED, RESOLVED),
                Arguments.of(ASSIGNED, CLOSED),
                Arguments.of(IN_PROGRESS, ASSIGNED),
                Arguments.of(RESOLVED, CLOSED),
                Arguments.of(CLOSED, REOPENED),
                Arguments.of(CLOSED, ASSIGNED),
                Arguments.of(REOPENED, IN_PROGRESS)
        );
    }

    @ParameterizedTest
    @MethodSource("invalidTransitions")
    void shouldRejectInvalidTransitions(IncidentStatus from, IncidentStatus to) {
        assertFalse(stateMachine.canTransition(from, to));
        assertThrows(InvalidStateTransitionException.class,
                () -> stateMachine.validateTransition(from, to));
    }

    @Test
    void closedShouldHaveNoValidTransitions() {
        for (IncidentStatus status : IncidentStatus.values()) {
            assertFalse(stateMachine.canTransition(CLOSED, status));
        }
    }
}
