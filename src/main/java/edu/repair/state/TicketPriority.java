package edu.repair.state;

/** 优先级及对应的 SLA 小时数（due_at = created_at + slaHours）。 */
public enum TicketPriority {
    LOW(72),
    NORMAL(48),
    HIGH(24),
    URGENT(4);

    private final int slaHours;

    TicketPriority(int slaHours) {
        this.slaHours = slaHours;
    }

    public int slaHours() {
        return slaHours;
    }
}
