package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 派单时展示的维修工 + 当前在办（ASSIGNED / IN_PROGRESS）工单数。 */
public record TechnicianLoadView(long id, String username, String displayName, String phone, long activeCount) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("username", username);
        m.put("displayName", displayName);
        m.put("phone", phone);
        m.put("activeCount", activeCount);
        return Json.value(m);
    }
}
