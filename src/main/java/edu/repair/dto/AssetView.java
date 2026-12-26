package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 资产列表/详情用视图（含分类名、在办单数）。 */
public record AssetView(long id, String code, String name, int categoryId, String categoryName,
                        String building, String location, String status, String note,
                        String createdAt, long openTicketCount) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("code", code);
        m.put("name", name);
        m.put("categoryId", categoryId);
        m.put("categoryName", categoryName);
        m.put("building", building);
        m.put("location", location);
        m.put("status", status);
        m.put("note", note);
        m.put("createdAt", createdAt);
        m.put("openTicketCount", openTicketCount);
        return Json.value(m);
    }
}
