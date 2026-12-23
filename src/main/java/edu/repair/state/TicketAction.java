package edu.repair.state;

/** 工单可执行的 8 个动作（与 TicketStateMachine 的转换表一一对应）。 */
public enum TicketAction {
    SUBMIT, ASSIGN, REASSIGN, ACCEPT, COMPLETE, CONFIRM, REJECT, CANCEL
}
