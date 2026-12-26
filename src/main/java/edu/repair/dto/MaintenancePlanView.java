package edu.repair.dto;

import edu.repair.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** 预防性维护计划（含资产/楼栋 + dueState：OVERDUE / DUE_SOON / OK）。 */
public record MaintenancePlanView(long id, long assetId, String assetCode, String assetName, String building,
                                  String title, int cycleDays, String lastDoneAt, String nextDueAt,
                                  boolean enabled, String dueState) {
    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("assetId", assetId);
        m.put("assetCode", assetCode);
        m.put("assetName", assetName);
        m.put("building", building);
        m.put("title", title);
        m.put("cycleDays", cycleDays);
        m.put("lastDoneAt", lastDoneAt);
        m.put("nextDueAt", nextDueAt);
        m.put("enabled", enabled);
        m.put("dueState", dueState);
        return Json.value(m);
    }
}
