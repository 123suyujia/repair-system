package edu.repair.dto;

import java.util.List;

/** 工单详情 = TicketView 的所有字段 + events 时间线。 */
public record TicketDetailView(TicketView ticket, List<TicketEventView> events) {
    public String toJson() {
        String base = ticket.toJson();
        StringBuilder eventsJson = new StringBuilder("[");
        for (int i = 0; i < events.size(); i++) {
            if (i > 0) eventsJson.append(',');
            eventsJson.append(events.get(i).toJson());
        }
        eventsJson.append(']');
        // 把 events 塞进 TicketView 的 JSON 对象里
        return base.substring(0, base.length() - 1) + ",\"events\":" + eventsJson + "}";
    }
}
