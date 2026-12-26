package edu.repair.state;

import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 状态机纯逻辑测试：48 种 (from, action) 组合逐一枚举，再测角色/归属/允许动作。 */
class TicketStateMachineTest {

    private static TicketStatus expected(TicketStatus from, TicketAction action) {
        if (from == TicketStatus.PENDING && action == TicketAction.ASSIGN) return TicketStatus.ASSIGNED;
        if (from == TicketStatus.ASSIGNED && action == TicketAction.REASSIGN) return TicketStatus.ASSIGNED;
        if (from == TicketStatus.IN_PROGRESS && action == TicketAction.REASSIGN) return TicketStatus.ASSIGNED;
        if (from == TicketStatus.ASSIGNED && action == TicketAction.ACCEPT) return TicketStatus.IN_PROGRESS;
        if (from == TicketStatus.IN_PROGRESS && action == TicketAction.COMPLETE) return TicketStatus.COMPLETED;
        if (from == TicketStatus.COMPLETED && action == TicketAction.CONFIRM) return TicketStatus.CLOSED;
        if (from == TicketStatus.COMPLETED && action == TicketAction.REJECT) return TicketStatus.IN_PROGRESS;
        if (from == TicketStatus.PENDING && action == TicketAction.CANCEL) return TicketStatus.CANCELLED;
        return null;
    }

    @Test
    void allFortyEightFromActionPairsMatchTheTable() {
        int legal = 0;
        for (TicketStatus from : TicketStatus.values()) {
            for (TicketAction action : TicketAction.values()) {
                TicketStatus expect = expected(from, action);
                assertEquals(expect, TicketStateMachine.targetOf(from, action), from + " + " + action);
                if (expect != null) legal++;
            }
        }
        assertEquals(8, legal, "合法迁移正好 8 条");
    }

    @Test
    void assignOnlyAllowedForAdminOnPending() {
        assertEquals(TicketStatus.ASSIGNED,
                TicketStateMachine.check(TicketStatus.PENDING, TicketAction.ASSIGN, Role.ADMIN, 1, 4, null));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.PENDING, TicketAction.ASSIGN,
                Role.STUDENT, 4, 4, null));
        assertCode(409, () -> TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.ASSIGN,
                Role.ADMIN, 1, 4, 2L));
    }

    @Test
    void acceptOnlyByTheAssignedTechnician() {
        assertEquals(TicketStatus.IN_PROGRESS,
                TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.ACCEPT, Role.TECHNICIAN, 2, 4, 2L));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.ACCEPT,
                Role.TECHNICIAN, 3, 4, 2L));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.ACCEPT,
                Role.STUDENT, 4, 4, 2L));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.ACCEPT,
                Role.ADMIN, 1, 4, 2L));
    }

    @Test
    void completeNeedsAssigneeAndInProgress() {
        assertEquals(TicketStatus.COMPLETED,
                TicketStateMachine.check(TicketStatus.IN_PROGRESS, TicketAction.COMPLETE, Role.TECHNICIAN, 2, 4, 2L));
        assertCode(409, () -> TicketStateMachine.check(TicketStatus.ASSIGNED, TicketAction.COMPLETE,
                Role.TECHNICIAN, 2, 4, 2L));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.IN_PROGRESS, TicketAction.COMPLETE,
                Role.TECHNICIAN, 3, 4, 2L));
    }

    @Test
    void reporterOnlyCanConfirmOrRejectOrCancelOwnTicket() {
        assertEquals(TicketStatus.CLOSED,
                TicketStateMachine.check(TicketStatus.COMPLETED, TicketAction.CONFIRM, Role.STUDENT, 4, 4, 2L));
        assertEquals(TicketStatus.IN_PROGRESS,
                TicketStateMachine.check(TicketStatus.COMPLETED, TicketAction.REJECT, Role.STUDENT, 4, 4, 2L));
        assertEquals(TicketStatus.CANCELLED,
                TicketStateMachine.check(TicketStatus.PENDING, TicketAction.CANCEL, Role.STUDENT, 4, 4, null));

        assertCode(403, () -> TicketStateMachine.check(TicketStatus.COMPLETED, TicketAction.CONFIRM,
                Role.STUDENT, 5, 4, 2L));
        assertCode(403, () -> TicketStateMachine.check(TicketStatus.COMPLETED, TicketAction.CONFIRM,
                Role.ADMIN, 1, 4, 2L));
        assertCode(409, () -> TicketStateMachine.check(TicketStatus.PENDING, TicketAction.CONFIRM,
                Role.STUDENT, 4, 4, null));
        assertCode(409, () -> TicketStateMachine.check(TicketStatus.CLOSED, TicketAction.CONFIRM,
                Role.STUDENT, 4, 4, 2L));
    }

    @Test
    void allowedActionsMatchWhatTheUiShouldShow() {
        assertEquals(List.of(TicketAction.ASSIGN),
                TicketStateMachine.allowedActions(TicketStatus.PENDING, Role.ADMIN, 1, 4, null));
        assertEquals(List.of(TicketAction.CANCEL),
                TicketStateMachine.allowedActions(TicketStatus.PENDING, Role.STUDENT, 4, 4, null));
        assertEquals(List.of(TicketAction.ACCEPT),
                TicketStateMachine.allowedActions(TicketStatus.ASSIGNED, Role.TECHNICIAN, 2, 4, 2L));
        assertEquals(List.of(TicketAction.COMPLETE),
                TicketStateMachine.allowedActions(TicketStatus.IN_PROGRESS, Role.TECHNICIAN, 2, 4, 2L));
        assertEquals(List.of(TicketAction.CONFIRM, TicketAction.REJECT),
                TicketStateMachine.allowedActions(TicketStatus.COMPLETED, Role.STUDENT, 4, 4, 2L));
        assertTrue(TicketStateMachine.allowedActions(TicketStatus.CLOSED, Role.ADMIN, 1, 4, 2L).isEmpty());
    }

    @Test
    void submitIsNotATransition() {
        assertNull(TicketStateMachine.targetOf(TicketStatus.PENDING, TicketAction.SUBMIT));
        assertCode(400, () -> TicketStateMachine.check(TicketStatus.PENDING, TicketAction.SUBMIT,
                Role.STUDENT, 4, 4, null));
    }

    private static void assertCode(int expected, Runnable r) {
        ApiException e = assertThrows(ApiException.class, r::run);
        assertEquals(expected, e.httpStatus());
    }
}
