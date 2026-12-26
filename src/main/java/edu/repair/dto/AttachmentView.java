package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 前端看到的一张照片：不含服务器上的 storedName，只给 /api/attachments/{id} 的 url。 */
public record AttachmentView(long id, long ticketId, String kind, String originalName,
                             String contentType, long sizeBytes, String uploaderName, String createdAt,
                             String note) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("ticketId", ticketId);
        m.put("kind", kind);
        m.put("originalName", originalName);
        m.put("contentType", contentType);
        m.put("sizeBytes", sizeBytes);
        m.put("uploaderName", uploaderName);
        m.put("createdAt", createdAt);
        m.put("note", note);
        m.put("url", "api/attachments/" + id);
        return Json.value(m);
    }
}
