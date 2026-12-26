package edu.repair.dto;

import java.util.List;

/** 通知列表分页结果（带未读总数）。 */
public record NotificationPage(List<NotificationView> items, int page, int size, long total, long unread) {
    public String toJson() {
        StringBuilder sb = new StringBuilder("{\"items\":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(items.get(i).toJson());
        }
        int totalPages = size <= 0 ? 0 : (int) ((total + size - 1) / size);
        sb.append("],\"page\":").append(page)
          .append(",\"size\":").append(size)
          .append(",\"total\":").append(total)
          .append(",\"totalPages\":").append(totalPages)
          .append(",\"unread\":").append(unread)
          .append('}');
        return sb.toString();
    }
}
