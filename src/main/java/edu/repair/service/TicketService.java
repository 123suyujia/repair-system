package edu.repair.service;

import edu.repair.dao.CategoryDao;
import edu.repair.dao.TicketDao;
import edu.repair.dao.TicketEventDao;
import edu.repair.dto.PageResult;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketDetailView;
import edu.repair.dto.TicketEventView;
import edu.repair.dto.TicketView;
import edu.repair.exception.ApiException;
import edu.repair.model.Category;
import edu.repair.model.Role;
import edu.repair.state.TicketPriority;
import edu.repair.state.TicketStatus;
import edu.repair.util.Db;
import edu.repair.util.TicketNo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** 报修单用例：提交、列表（按角色）、详情。 */
public final class TicketService {
    private TicketService() {}

    // ---------- 创建 ----------

    public static TicketView create(SessionUser user, String title, String description,
                                    String categoryIdParam, String location, String priorityParam) {
        String t = title == null ? "" : title.trim();
        String d = description == null ? "" : description.trim();
        String loc = location == null ? "" : location.trim();

        if (t.isEmpty()) throw ApiException.badRequest("标题不能为空");
        if (t.length() > 100) throw ApiException.badRequest("标题最多 100 字");
        if (d.isEmpty()) throw ApiException.badRequest("描述不能为空");
        if (d.length() > 2000) throw ApiException.badRequest("描述最多 2000 字");
        if (loc.isEmpty()) throw ApiException.badRequest("地点不能为空");
        if (loc.length() > 120) throw ApiException.badRequest("地点最多 120 字");

        int categoryId;
        try {
            categoryId = Integer.parseInt(categoryIdParam == null ? "" : categoryIdParam.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("分类不合法");
        }

        TicketPriority priority;
        if (priorityParam == null || priorityParam.isBlank()) {
            priority = TicketPriority.NORMAL;
        } else {
            try {
                priority = TicketPriority.valueOf(priorityParam.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("优先级不合法（LOW/NORMAL/HIGH/URGENT）");
            }
        }

        final int catId = categoryId;
        final TicketPriority pri = priority;

        return Db.inTransaction(c -> {
            Category category = CategoryDao.findById(c, catId);
            if (category == null || !category.active()) {
                throw ApiException.badRequest("分类不存在或已停用");
            }

            LocalDateTime now = LocalDateTime.now();
            String prefix = TicketNo.todayPrefix();
            String maxNo = TicketDao.findMaxTicketNoForDateLike(c, prefix + "%");
            int seq = 1;
            if (maxNo != null && maxNo.length() > prefix.length()) {
                try {
                    seq = Integer.parseInt(maxNo.substring(prefix.length())) + 1;
                } catch (NumberFormatException ignore) {
                    seq = 1;
                }
            }
            String ticketNo = prefix + String.format("%04d", seq);
            LocalDateTime dueAt = now.plusHours(pri.slaHours());

            long id = TicketDao.insert(c, ticketNo, t, d, catId, loc, user.id(),
                    pri.name(), TicketStatus.PENDING.name(), 0, dueAt);
            TicketEventDao.insert(c, id, user.id(), "SUBMIT", null,
                    TicketStatus.PENDING.name(), null);

            return TicketDao.findById(c, id);
        });
    }

    // ---------- 列表 ----------

    public static PageResult list(SessionUser user, String statusParam, String categoryIdParam,
                                  String keyword, String pageParam, String sizeParam) {
        TicketStatus status = parseStatus(statusParam);
        Integer categoryId = parseOptionalInt(categoryIdParam, "categoryId");

        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 10, "size");
        if (size > 50) size = 50;

        TicketDao.Scope scope = switch (user.role()) {
            case STUDENT -> TicketDao.Scope.REPORTER;
            case TECHNICIAN -> TicketDao.Scope.ASSIGNEE;
            case ADMIN -> TicketDao.Scope.ALL;
        };

        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.isEmpty()) kw = null;

        final TicketStatus st = status;
        final Integer cat = categoryId;
        final String k = kw;
        final int offset = (page - 1) * size;
        final int lim = size;

        long total = Db.inConnection(c -> TicketDao.count(c, scope, user.id(), st, cat, k));
        List<TicketView> items = Db.inConnection(c ->
                TicketDao.findPage(c, scope, user.id(), st, cat, k, offset, lim));

        return new PageResult(items, page, size, total);
    }

    // ---------- 详情 ----------

    public static TicketDetailView detail(SessionUser user, long id) {
        return Db.inConnection(c -> {
            TicketView t = TicketDao.findById(c, id);
            if (t == null) {
                throw ApiException.notFound("工单不存在");
            }
            checkCanView(user, t);
            List<TicketEventView> events = TicketEventDao.findByTicket(c, id);
            return new TicketDetailView(t, events);
        });
    }

    /** 谁能看这张单：管理员全部；学生仅自己的；维修工仅派给自己的。 */
    public static void checkCanView(SessionUser user, TicketView t) {
        if (user.role() == Role.ADMIN) {
            return;
        }
        if (user.role() == Role.STUDENT) {
            if (t.reporterId() != user.id()) {
                throw ApiException.forbidden("无权查看该工单");
            }
            return;
        }
        if (t.assigneeId() == null || t.assigneeId() != user.id()) {
            throw ApiException.forbidden("无权查看该工单");
        }
    }

    // ---------- 参数解析小工具 ----------

    private static TicketStatus parseStatus(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return TicketStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("status 取值非法");
        }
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
