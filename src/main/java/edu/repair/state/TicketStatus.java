package edu.repair.state;

/** 工单六状态：待派单 → 已派单 → 处理中 → 待验收 → 已关闭（另有已取消）。 */
public enum TicketStatus {
    PENDING("待派单"),
    ASSIGNED("已派单"),
    IN_PROGRESS("处理中"),
    COMPLETED("待验收"),
    CLOSED("已关闭"),
    CANCELLED("已取消");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isOpen() {
        return this != CLOSED && this != CANCELLED;
    }
}
