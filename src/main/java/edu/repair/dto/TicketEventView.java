package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 工单时间线的一条：谁 / 做了什么 / from→to / 备注 / 时间。 */
public record TicketEventView(
        long id, String action, Long actorId, String actorName,
        String fromStatus, String toStatus, String note, String createdAt
) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("action", action);
        m.put("actorId", actorId);
        m.put("actorName", actorName);
        m.put("fromStatus", fromStatus);
        m.put("toStatus", toStatus);
        m.put("note", note);
        m.put("createdAt", createdAt);
        return Json.value(m);
    }
}
