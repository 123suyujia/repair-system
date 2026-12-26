package edu.repair.dto;

import edu.repair.util.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 看板/统计 overview（按登录用户角色自动限定范围：管理员全局、学生自己报的、维修工派给自己的）。 */
public record StatsOverview(
        String scope,
        long total,
        Map<String, Long> byStatus,
        long overdue,
        Double mttrHours,
        long slaEvaluated,
        long slaMet,
        Double slaMetRate,
        Double satisfactionAvg,
        long satisfactionCount,
        List<CategoryCount> byCategory,
        List<Hotspot> highFrequency,
        List<LocationCount> topLocations,
        List<MonthCount> monthlyTrend
) {
    public record CategoryCount(int categoryId, String name, long count) {}
    public record Hotspot(String location, int categoryId, String categoryName, long count, Long latestTicketId) {}
    public record LocationCount(String location, long count) {}
    public record MonthCount(String month, long count) {}

    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("scope", scope);
        m.put("total", total);
        m.put("byStatus", byStatus);
        m.put("overdue", overdue);
        m.put("mttrHours", mttrHours);
        m.put("slaEvaluated", slaEvaluated);
        m.put("slaMet", slaMet);
        m.put("slaMetRate", slaMetRate);
        m.put("satisfactionAvg", satisfactionAvg);
        m.put("satisfactionCount", satisfactionCount);

        List<Map<String, Object>> cats = new ArrayList<>();
        for (CategoryCount c : byCategory) {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("categoryId", c.categoryId());
            cm.put("name", c.name());
            cm.put("count", c.count());
            cats.add(cm);
        }
        m.put("byCategory", cats);

        List<Map<String, Object>> hots = new ArrayList<>();
        for (Hotspot h : highFrequency) {
            Map<String, Object> hm = new LinkedHashMap<>();
            hm.put("location", h.location());
            hm.put("categoryId", h.categoryId());
            hm.put("categoryName", h.categoryName());
            hm.put("count", h.count());
            hm.put("latestTicketId", h.latestTicketId());
            hots.add(hm);
        }
        m.put("highFrequency", hots);

        List<Map<String, Object>> tops = new ArrayList<>();
        for (LocationCount x : topLocations) {
            Map<String, Object> xm = new LinkedHashMap<>();
            xm.put("location", x.location());
            xm.put("count", x.count());
            tops.add(xm);
        }
        m.put("topLocations", tops);

        List<Map<String, Object>> months = new ArrayList<>();
        for (MonthCount x : monthlyTrend) {
            Map<String, Object> xm = new LinkedHashMap<>();
            xm.put("month", x.month());
            xm.put("count", x.count());
            months.add(xm);
        }
        m.put("monthlyTrend", months);
        return Json.value(m);
    }
}
