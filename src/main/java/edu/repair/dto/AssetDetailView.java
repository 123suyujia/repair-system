package edu.repair.dto;

import java.util.List;

/** 资产详情 = AssetView 字段 + 该设备的历史工单（按查看人权限过滤）。 */
public record AssetDetailView(AssetView asset, List<TicketView> tickets) {
    public String toJson() {
        String base = asset.toJson();
        StringBuilder sb = new StringBuilder(base.substring(0, base.length() - 1));
        sb.append(",\"tickets\":[");
        for (int i = 0; i < tickets.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(tickets.get(i).toJson());
        }
        sb.append("]}");
        return sb.toString();
    }
}
