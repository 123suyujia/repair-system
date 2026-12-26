package edu.repair.dto;

import edu.repair.state.TicketAction;
import edu.repair.util.Json;

import java.util.List;

/** 工单详情 = TicketView 的所有字段 + events 时间线 + allowedActions（当前用户能做哪些按钮）。 */
public record TicketDetailView(TicketView ticket, List<TicketEventView> events,
                               List<TicketAction> allowedActions, List<AttachmentView> attachments) {
    public String toJson() {
        String base = ticket.toJson();
        StringBuilder sb = new StringBuilder(base.substring(0, base.length() - 1));

        sb.append(",\"events\":[");
        for (int i = 0; i < events.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(events.get(i).toJson());
        }

        sb.append("],\"allowedActions\":[");
        for (int i = 0; i < allowedActions.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Json.quote(allowedActions.get(i).name()));
        }
        sb.append("],\"attachments\":[");
        for (int i = 0; i < attachments.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(attachments.get(i).toJson());
        }
        sb.append("]}");
        return sb.toString();
    }
}
