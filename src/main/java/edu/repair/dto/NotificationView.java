package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 站内通知视图（带关联工单单号/标题，方便点击跳转）。 */
public record NotificationView(long id, Long ticketId, String ticketNo, String ticketTitle,
                               String type, String content, boolean read, String createdAt) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("ticketId", ticketId);
        m.put("ticketNo", ticketNo);
        m.put("ticketTitle", ticketTitle);
        m.put("type", type);
        m.put("content", content);
        m.put("read", read);
        m.put("createdAt", createdAt);
        return Json.value(m);
    }
}
