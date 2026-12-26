package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 工单列表/详情用的视图（含分类名、报修人/维修工姓名，不含内部无关字段）。 */
public record TicketView(
        long id,
        String ticketNo,
        String title,
        String description,
        int categoryId,
        String categoryName,
        String location,
        String building,
        Long assetId,
        String assetCode,
        String assetName,
        long reporterId,
        String reporterName,
        Long assigneeId,
        String assigneeName,
        String priority,
        String status,
        int version,
        String dueAt,
        String preferredAt,
        String acceptedAt,
        String completedAt,
        String closedAt,
        String completionNote,
        Integer rating,
        String ratingComment,
        String createdAt,
        String updatedAt,
        boolean overdue
) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("ticketNo", ticketNo);
        m.put("title", title);
        m.put("description", description);
        m.put("categoryId", categoryId);
        m.put("categoryName", categoryName);
        m.put("location", location);
        m.put("building", building);
        m.put("assetId", assetId);
        m.put("assetCode", assetCode);
        m.put("assetName", assetName);
        m.put("reporterId", reporterId);
        m.put("reporterName", reporterName);
        m.put("assigneeId", assigneeId);
        m.put("assigneeName", assigneeName);
        m.put("priority", priority);
        m.put("status", status);
        m.put("version", version);
        m.put("dueAt", dueAt);
        m.put("preferredAt", preferredAt);
        m.put("acceptedAt", acceptedAt);
        m.put("completedAt", completedAt);
        m.put("closedAt", closedAt);
        m.put("completionNote", completionNote);
        m.put("rating", rating);
        m.put("ratingComment", ratingComment);
        m.put("createdAt", createdAt);
        m.put("updatedAt", updatedAt);
        m.put("overdue", overdue);
        return Json.value(m);
    }
}
