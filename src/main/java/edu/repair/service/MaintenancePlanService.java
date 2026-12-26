package edu.repair.service;

import edu.repair.dao.AssetDao;
import edu.repair.dao.MaintenancePlanDao;
import edu.repair.dto.MaintenancePlanPage;
import edu.repair.dto.MaintenancePlanView;
import edu.repair.dto.SessionUser;
import edu.repair.exception.ApiException;
import edu.repair.util.Db;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 预防性维护：列表（逾期/即将到期/全部）、新增、标记完成、summary。 */
public final class MaintenancePlanService {
    private MaintenancePlanService() {}

    public static MaintenancePlanPage list(String filterParam, String pageParam, String sizeParam) {
        String filter = filterParam == null ? "all" : filterParam.trim().toLowerCase(Locale.ROOT);
        if (!filter.equals("all") && !filter.equals("overdue") && !filter.equals("soon") && !filter.equals("due")) {
            throw ApiException.badRequest("filter 只能是 all/overdue/soon/due");
        }
        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 20, "size");
        if (size > 100) size = 100;
        final int safeSize = size;
        final int offset = (page - 1) * safeSize;
        final String f = filter;

        long total = Db.inConnection(c -> MaintenancePlanDao.count(c, f));
        List<MaintenancePlanView> items = Db.inConnection(c ->
                MaintenancePlanDao.findPage(c, f, offset, safeSize));
        return new MaintenancePlanPage(items, page, safeSize, total);
    }

    /** 看板用：{overdue, dueSoon, total}（只统计 enabled=1 的）。 */
    public static String summary() {
        return Db.inConnection(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("overdue", MaintenancePlanDao.count(c, "overdue"));
            m.put("dueSoon", MaintenancePlanDao.count(c, "soon"));
            m.put("total", MaintenancePlanDao.count(c, "all"));
            return edu.repair.util.Json.value(m);
        });
    }

    public static MaintenancePlanView create(String assetIdParam, String titleParam, String cycleDaysParam) {
        long assetId;
        try {
            assetId = Long.parseLong(assetIdParam == null ? "" : assetIdParam.trim());
            if (assetId <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("请选择资产（assetId）");
        }
        String title = titleParam == null ? "" : titleParam.trim();
        if (title.isEmpty()) throw ApiException.badRequest("保养项名称不能为空");
        if (title.length() > 100) throw ApiException.badRequest("保养项名称最多 100 字");

        int cycleDays;
        try {
            cycleDays = Integer.parseInt(cycleDaysParam == null ? "" : cycleDaysParam.trim());
            if (cycleDays < 1 || cycleDays > 3650) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("周期天数必须在 1–3650 之间");
        }

        return Db.inTransaction(c -> {
            if (AssetDao.findById(c, assetId) == null) throw ApiException.badRequest("资产不存在");
            long id = MaintenancePlanDao.insert(c, assetId, title, cycleDays);
            return MaintenancePlanDao.findById(c, id);
        });
    }

    public static MaintenancePlanView markDone(long id) {
        return Db.inTransaction(c -> {
            if (MaintenancePlanDao.findById(c, id) == null) throw ApiException.notFound("保养计划不存在");
            MaintenancePlanDao.markDone(c, id);
            return MaintenancePlanDao.findById(c, id);
        });
    }

    private static int parsePositiveInt(String value, int def, String name) {
        if (value == null || value.isBlank()) return def;
        try {
            int v = Integer.parseInt(value.trim());
            if (v < 1) throw ApiException.badRequest(name + " 必须 >= 1");
            return v;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(name + " 必须是整数");
        }
    }
}
