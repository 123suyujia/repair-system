package edu.repair.service;

import edu.repair.dao.AssetDao;
import edu.repair.dao.CategoryDao;
import edu.repair.dao.TicketDao;
import edu.repair.dto.AssetDetailView;
import edu.repair.dto.AssetPage;
import edu.repair.dto.AssetView;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketView;
import edu.repair.exception.ApiException;
import edu.repair.model.Category;
import edu.repair.model.Role;
import edu.repair.util.Db;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 资产台账：列表（宿管按本楼栋）、详情含历史工单、管理员新增/修改。 */
public final class AssetService {
    private AssetService() {}

    // ---------- 列表 / 详情 ----------

    public static AssetPage list(SessionUser user, String keyword, String buildingParam,
                                 String categoryIdParam, String statusParam,
                                 String pageParam, String sizeParam) {
        String building = buildingParam == null ? null : buildingParam.trim();
        if (building != null && building.isEmpty()) building = null;
        if (user.role() == Role.DORM_MANAGER) {
            building = user.building();   // 宿管只能看自己楼栋
        }
        Integer categoryId = parseOptionalInt(categoryIdParam, "categoryId");
        String status = parseStatus(statusParam, null);

        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 20, "size");
        if (size > 50) size = 50;

        final String b = building;
        final Integer cat = categoryId;
        final String st = status;
        final String kw = keyword == null ? null : keyword.trim();
        final int offset = (page - 1) * size;
        final int limit = size;

        long total = Db.inConnection(c -> AssetDao.count(c, kw, b, cat, st));
        List<AssetView> items = Db.inConnection(c -> AssetDao.findPage(c, kw, b, cat, st, offset, limit));
        return new AssetPage(items, page, size, total);
    }

    public static AssetDetailView detail(SessionUser user, long id) {
        return Db.inConnection(c -> {
            AssetView a = AssetDao.findById(c, id);
            if (a == null) throw ApiException.notFound("资产不存在");
            if (user.role() == Role.DORM_MANAGER
                    && (user.building() == null || !user.building().equals(a.building()))) {
                throw ApiException.forbidden("只能查看本楼栋的资产");
            }

            List<TicketView> all = TicketDao.findByAsset(c, id);
            List<TicketView> visible = new ArrayList<>();
            for (TicketView t : all) {
                if (canSeeTicket(user, t)) visible.add(t);
            }
            return new AssetDetailView(a, visible);
        });
    }

    /** 资产历史工单的可见性（与工单详情一致）：管理员/宿管=全；学生=自己的；维修工=派给自己的。 */
    private static boolean canSeeTicket(SessionUser user, TicketView t) {
        if (user.role() == Role.ADMIN || user.role() == Role.DORM_MANAGER) return true;
        if (user.role() == Role.STUDENT) return t.reporterId() == user.id();
        return t.assigneeId() != null && t.assigneeId() == user.id();
    }

    // ---------- 管理员：新增 / 修改 ----------

    public static AssetView create(String codeParam, String nameParam, String categoryIdParam,
                                   String buildingParam, String locationParam, String noteParam,
                                   String statusParam) {
        String code = codeParam == null ? "" : codeParam.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9_-]{2,32}")) {
            throw ApiException.badRequest("资产码需为 2-32 位字母/数字/-/_");
        }
        String name = requiredText(nameParam, "名称", 100);
        int categoryId = parseCategoryId(categoryIdParam);
        String building = parseBuilding(buildingParam);
        String location = requiredText(locationParam, "地点", 120);
        String note = optionalText(noteParam, 255);
        String status = parseStatus(statusParam, "NORMAL");

        return Db.inTransaction(c -> {
            if (AssetDao.existsCode(c, code)) throw ApiException.badRequest("资产码已存在");
            Category cat = CategoryDao.findById(c, categoryId);
            if (cat == null) throw ApiException.badRequest("分类不存在");
            long id = AssetDao.insert(c, code, name, categoryId, building, location, status, note);
            return AssetDao.findById(c, id);
        });
    }

    public static AssetView update(long id, String nameParam, String categoryIdParam,
                                   String buildingParam, String locationParam, String noteParam,
                                   String statusParam) {
        String name = requiredText(nameParam, "名称", 100);
        int categoryId = parseCategoryId(categoryIdParam);
        String building = parseBuilding(buildingParam);
        String location = requiredText(locationParam, "地点", 120);
        String note = optionalText(noteParam, 255);
        String status = parseStatus(statusParam, "NORMAL");

        return Db.inTransaction(c -> {
            AssetView old = AssetDao.findById(c, id);
            if (old == null) throw ApiException.notFound("资产不存在");
            Category cat = CategoryDao.findById(c, categoryId);
            if (cat == null) throw ApiException.badRequest("分类不存在");
            AssetDao.update(c, id, name, categoryId, building, location, status, note);
            return AssetDao.findById(c, id);
        });
    }

    // ---------- 校验小工具 ----------

    private static String requiredText(String value, String label, int max) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) throw ApiException.badRequest(label + "不能为空");
        if (v.length() > max) throw ApiException.badRequest(label + "最多 " + max + " 字");
        return v;
    }

    private static String optionalText(String value, int max) {
        String v = value == null ? null : value.trim();
        if (v != null && v.isEmpty()) v = null;
        if (v != null && v.length() > max) throw ApiException.badRequest("备注最多 " + max + " 字");
        return v;
    }

    private static int parseCategoryId(String value) {
        try {
            int v = Integer.parseInt(value == null ? "" : value.trim());
            if (v <= 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("分类不合法");
        }
    }

    private static String parseBuilding(String value) {
        String b = value == null ? "" : value.trim();
        if (b.isEmpty()) throw ApiException.badRequest("楼栋不能为空");
        if (!BuildingService.isValid(b)) throw ApiException.badRequest("楼栋不合法");
        return b;
    }

    private static String parseStatus(String value, String def) {
        if (value == null || value.isBlank()) return def;
        String v = value.trim().toUpperCase(Locale.ROOT);
        if (!v.equals("NORMAL") && !v.equals("REPAIRING") && !v.equals("RETIRED")) {
            throw ApiException.badRequest("资产状态不合法（NORMAL/REPAIRING/RETIRED）");
        }
        return v;
    }

    private static Integer parseOptionalInt(String value, String name) {
        if (value == null || value.isBlank()) return null;
        try {
            int v = Integer.parseInt(value.trim());
            if (v <= 0) throw ApiException.badRequest(name + " 必须为正整数");
            return v;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(name + " 必须是整数");
        }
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
