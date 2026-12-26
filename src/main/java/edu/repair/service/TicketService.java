package edu.repair.service;

import edu.repair.dao.AssetDao;
import edu.repair.dao.AttachmentDao;
import edu.repair.dao.CategoryDao;
import edu.repair.dao.NotificationDao;
import edu.repair.dao.TicketDao;
import edu.repair.dao.TicketEventDao;
import edu.repair.dao.UserDao;
import edu.repair.dto.AssetView;
import edu.repair.dto.AttachmentView;
import edu.repair.dto.PageResult;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketDetailView;
import edu.repair.dto.TicketEventView;
import edu.repair.dto.TicketView;
import edu.repair.dto.TransitionRequest;
import edu.repair.exception.ApiException;
import edu.repair.model.Category;
import edu.repair.model.Role;
import edu.repair.model.User;
import edu.repair.state.TicketAction;
import edu.repair.state.TicketPriority;
import edu.repair.state.TicketStateMachine;
import edu.repair.state.TicketStatus;
import edu.repair.util.Db;
import edu.repair.util.TicketNo;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** 报修单用例：提交、列表（按角色）、详情。 */
public final class TicketService {
    private TicketService() {}

    // ---------- 创建 ----------

    public static TicketView create(SessionUser user, String title, String description,
                                    String categoryIdParam, String location, String buildingParam,
                                    String assetIdParam, String preferredAtParam, String priorityParam) {
        String t = title == null ? "" : title.trim();
        String d = description == null ? "" : description.trim();
        String loc = location == null ? "" : location.trim();

        if (t.isEmpty()) throw ApiException.badRequest("标题不能为空");
        if (t.length() > 100) throw ApiException.badRequest("标题最多 100 字");
        if (d.isEmpty()) throw ApiException.badRequest("描述不能为空");
        if (d.length() > 2000) throw ApiException.badRequest("描述最多 2000 字");
        if (loc.isEmpty()) throw ApiException.badRequest("地点不能为空");
        if (loc.length() > 120) throw ApiException.badRequest("地点最多 120 字");

        String bld = buildingParam == null ? "" : buildingParam.trim();
        if (bld.isEmpty()) throw ApiException.badRequest("楼栋不能为空");
        if (!BuildingService.isValid(bld)) throw ApiException.badRequest("楼栋不合法");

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

        LocalDateTime preferredAt = null;
        if (preferredAtParam != null && !preferredAtParam.isBlank()) {
            String pv = preferredAtParam.trim().replace('T', ' ');
            if (pv.length() == 16) pv += ":00";
            try {
                preferredAt = LocalDateTime.parse(pv,
                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            } catch (java.time.format.DateTimeParseException e) {
                throw ApiException.badRequest("期望上门时间格式不对");
            }
            LocalDateTime now = LocalDateTime.now();
            if (!preferredAt.isAfter(now)) {
                throw ApiException.badRequest("期望上门时间必须晚于现在");
            }
            if (preferredAt.isAfter(now.plusDays(60))) {
                throw ApiException.badRequest("期望上门时间最远可选 60 天内");
            }
        }

        Long assetId = null;
        if (assetIdParam != null && !assetIdParam.isBlank()) {
            try {
                assetId = Long.parseLong(assetIdParam.trim());
                if (assetId <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("assetId 不合法");
            }
        }

        final int catId = categoryId;
        final TicketPriority pri = priority;
        final Long aid = assetId;
        final LocalDateTime pref = preferredAt;

        return createOnce(user, t, d, catId, loc, bld, aid, pref, pri);
    }

    private static TicketView createOnce(SessionUser user, String t, String d, int catId,
                                         String loc, String building, Long assetId,
                                         LocalDateTime preferredAt, TicketPriority pri) {
        return Db.inTransaction(c -> {
            int useCatId = catId;
            String useLoc = loc;
            String useBuilding = building;

            if (assetId != null) {
                // 选了资产：用它台账上的 分类/楼栋/地点 覆盖表单值（单一真相来源）
                AssetView asset = AssetDao.findById(c, assetId);
                if (asset == null) throw ApiException.badRequest("资产不存在");
                if ("RETIRED".equals(asset.status())) {
                    throw ApiException.badRequest("该资产已停用，不能报修");
                }
                useCatId = asset.categoryId();
                useLoc = asset.location();
                useBuilding = asset.building();
            } else {
                Category category = CategoryDao.findById(c, catId);
                if (category == null || !category.active()) {
                    throw ApiException.badRequest("分类不存在或已停用");
                }
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime dueAt = now.plusHours(pri.slaHours());

            // 并发安全：先用唯一临时串插入拿自增 id，再用 id 生成正式单号（R<日期>-<id 补零>）。
            // 以前用 SELECT MAX(当天单号)+1，多个学生同时提交会撞唯一键 → 500。
            String tempNo = "TMP-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            long id = TicketDao.insert(c, tempNo, t, d, useCatId, useLoc, useBuilding, assetId, user.id(),
                    pri.name(), TicketStatus.PENDING.name(), 0, dueAt, preferredAt);
            String ticketNo = TicketNo.format(now.toLocalDate(), (int) id);
            TicketDao.updateTicketNo(c, id, ticketNo);

            TicketEventDao.insert(c, id, user.id(), "SUBMIT", null,
                    TicketStatus.PENDING.name(), null);

            for (User admin : UserDao.findByRole(c, Role.ADMIN)) {
                NotificationDao.insert(c, admin.id(), id, "SUBMITTED",
                        "新报修：" + ticketNo + " " + t + "（" + useLoc + "）");
            }

            return TicketDao.findById(c, id);
        });
    }

    // ---------- 列表 ----------

    public static PageResult list(SessionUser user, String statusParam, String categoryIdParam,
                                  String keyword, String pageParam, String sizeParam, String overdueParam) {
        TicketStatus status = parseStatus(statusParam);
        Integer categoryId = parseOptionalInt(categoryIdParam, "categoryId");
        Boolean overdue = parseOptionalBoolean(overdueParam, "overdue");

        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 10, "size");
        if (size > 50) size = 50;

        TicketDao.Scope scope = switch (user.role()) {
            case STUDENT -> TicketDao.Scope.REPORTER;
            case TECHNICIAN -> TicketDao.Scope.ASSIGNEE;
            case DORM_MANAGER -> TicketDao.Scope.BUILDING;
            case ADMIN -> TicketDao.Scope.ALL;
        };

        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.isEmpty()) kw = null;

        final TicketStatus st = status;
        final Integer cat = categoryId;
        final String k = kw;
        final Boolean od = overdue;
        final int offset = (page - 1) * size;
        final int lim = size;

        long total = Db.inConnection(c -> TicketDao.count(c, scope, user.id(), user.building(), st, cat, k, od));
        List<TicketView> items = Db.inConnection(c ->
                TicketDao.findPage(c, scope, user.id(), user.building(), st, cat, k, od, offset, lim));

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
            return buildDetail(c, user, t);
        });
    }

    private static TicketDetailView buildDetail(Connection c, SessionUser user, TicketView t) throws SQLException {
        List<TicketEventView> events = TicketEventDao.findByTicket(c, t.id());
        List<TicketAction> allowed = TicketStateMachine.allowedActions(
                TicketStatus.valueOf(t.status()), user.role(), user.id(), t.reporterId(), t.assigneeId());
        List<AttachmentView> attachments = AttachmentDao.findByTicket(c, t.id());
        return new TicketDetailView(t, events, allowed, attachments);
    }

    /** 谁能看这张单：管理员全部；学生仅自己的；维修工仅派给自己的。 */
    public static void checkCanView(SessionUser user, TicketView t) {
        if (user.role() == Role.ADMIN) {
            return;
        }
        if (user.role() == Role.DORM_MANAGER) {
            if (user.building() == null || !user.building().equals(t.building())) {
                throw ApiException.forbidden("只能查看本楼栋的工单");
            }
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

    // ---------- CSV 导出（管理员） ----------

    /**
     * 导出 CSV（第 1 行是表头，不含 BOM —— BOM 由 Servlet 写）。
     * 支持与列表相同的筛选：status / categoryId / keyword / overdue；最多 10000 条。
     */
    public static String exportCsv(SessionUser user, String statusParam, String categoryIdParam,
                                   String keyword, String overdueParam) {
        TicketStatus status = parseStatus(statusParam);
        Integer categoryId = parseOptionalInt(categoryIdParam, "categoryId");
        Boolean overdue = parseOptionalBoolean(overdueParam, "overdue");
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.isEmpty()) kw = null;

        final TicketStatus st = status;
        final Integer cat = categoryId;
        final String k = kw;
        final Boolean od = overdue;
        List<TicketView> items = Db.inConnection(c ->
                TicketDao.findPage(c, TicketDao.Scope.ALL, 0L, null, st, cat, k, od, 0, 10000));

        StringBuilder sb = new StringBuilder();
        sb.append("单号,标题,分类,地点,楼栋,优先级,状态,报修人,维修工,报修时间,期望完成,完工时间,关闭时间,是否超时,评分,评价\r\n");
        for (TicketView t : items) {
            sb.append(csv(t.ticketNo())).append(',')
              .append(csv(t.title())).append(',')
              .append(csv(t.categoryName())).append(',')
              .append(csv(t.location())).append(',')
              .append(csv(t.building())).append(',')
              .append(csv(t.priority())).append(',')
              .append(csv(t.status())).append(',')
              .append(csv(t.reporterName())).append(',')
              .append(csv(t.assigneeName())).append(',')
              .append(csv(t.createdAt())).append(',')
              .append(csv(t.dueAt())).append(',')
              .append(csv(t.completedAt())).append(',')
              .append(csv(t.closedAt())).append(',')
              .append(t.overdue() ? "是" : "否").append(',')
              .append(t.rating() == null ? "" : String.valueOf(t.rating())).append(',')
              .append(csv(t.ratingComment())).append("\r\n");
        }
        return sb.toString();
    }

    private static String csv(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // ---------- 状态流转（D4） ----------

    /**
     * 执行一个状态动作：
     *   权限（角色→归属→状态）→ 业务校验 → 条件 UPDATE（status + version 乐观锁）
     *   → ticket_event → notification（同一事务）
     * 并发时 affectedRows==0 → 409 CONFLICT。
     */
    public static TicketDetailView transition(SessionUser actor, long ticketId, TransitionRequest req) {
        TicketAction action = req.action();
        String note = normalizeText(req.note());
        String ratingComment = normalizeText(req.ratingComment());

        if (action == TicketAction.ASSIGN || action == TicketAction.REASSIGN) {
            if (req.assigneeId() == null) {
                throw ApiException.badRequest("请选择维修工（assigneeId）");
            }
        }
        if (action == TicketAction.COMPLETE && note == null) {
            throw ApiException.badRequest("完工必须填写处理说明");
        }
        if (action == TicketAction.REJECT && note == null) {
            throw ApiException.badRequest("驳回返工必须填写原因");
        }
        if (note != null && note.length() > 500) {
            throw ApiException.badRequest("备注最多 500 字");
        }
        if (req.rating() != null && (req.rating() < 1 || req.rating() > 5)) {
            throw ApiException.badRequest("评分必须在 1–5 之间");
        }
        if (ratingComment != null && ratingComment.length() > 500) {
            throw ApiException.badRequest("评价最多 500 字");
        }

        return Db.inTransaction(c -> {
            TicketView t = TicketDao.findById(c, ticketId);
            if (t == null) {
                throw ApiException.notFound("工单不存在");
            }

            TicketStatus from = TicketStatus.valueOf(t.status());
            TicketStatus to = TicketStateMachine.check(from, action, actor.role(), actor.id(),
                    t.reporterId(), t.assigneeId());

            User newAssignee = null;
            if (action == TicketAction.ASSIGN || action == TicketAction.REASSIGN) {
                newAssignee = UserDao.findById(c, req.assigneeId());
                if (newAssignee == null) throw ApiException.badRequest("维修工不存在");
                if (newAssignee.role() != Role.TECHNICIAN) throw ApiException.badRequest("只能派给维修工");
                if (!newAssignee.enabled()) throw ApiException.badRequest("该维修工已停用");
                if (action == TicketAction.REASSIGN && t.assigneeId() != null
                        && t.assigneeId().equals(newAssignee.id())) {
                    throw ApiException.badRequest("不能改派给当前维修工");
                }
            }

            int affected = switch (action) {
                case ASSIGN, REASSIGN ->
                        TicketDao.assign(c, ticketId, from, t.version(), req.assigneeId());
                case ACCEPT -> TicketDao.accept(c, ticketId, from, t.version());
                case COMPLETE -> TicketDao.complete(c, ticketId, from, t.version(), note);
                case CONFIRM -> TicketDao.confirm(c, ticketId, from, t.version(), req.rating(), ratingComment);
                case REJECT -> TicketDao.reject(c, ticketId, from, t.version());
                case CANCEL -> TicketDao.cancel(c, ticketId, from, t.version());
                case SUBMIT -> throw new IllegalStateException("SUBMIT 不能走 transition");
            };
            if (affected == 0) {
                throw new ApiException(409, "CONFLICT", "工单已被其他人处理，请刷新后重试");
            }

            TicketEventDao.insert(c, ticketId, actor.id(), action.name(), from.name(), to.name(),
                    action == TicketAction.CONFIRM ? ratingComment : note);

            String label = t.ticketNo() + " " + t.title();
            switch (action) {
                case ASSIGN -> {
                    NotificationDao.insert(c, newAssignee.id(), ticketId, "ASSIGNED",
                            "新派单：" + label + "（" + t.location() + "）");
                    NotificationDao.insert(c, t.reporterId(), ticketId, "ASSIGNED",
                            "您的报修 " + t.ticketNo() + " 已派单给 " + newAssignee.displayName());
                }
                case REASSIGN -> {
                    NotificationDao.insert(c, newAssignee.id(), ticketId, "REASSIGNED",
                            "改派单：" + label + "（" + t.location() + "）");
                    if (t.assigneeId() != null) {
                        NotificationDao.insert(c, t.assigneeId(), ticketId, "REASSIGNED",
                                "工单 " + t.ticketNo() + " 已改派给 " + newAssignee.displayName());
                    }
                    NotificationDao.insert(c, t.reporterId(), ticketId, "REASSIGNED",
                            "您的报修 " + t.ticketNo() + " 已改派给 " + newAssignee.displayName());
                }
                case ACCEPT -> NotificationDao.insert(c, t.reporterId(), ticketId, "ACCEPTED",
                        actor.displayName() + " 已接单：" + t.ticketNo() + " 正在处理");
                case COMPLETE -> NotificationDao.insert(c, t.reporterId(), ticketId, "COMPLETED",
                        "工单 " + t.ticketNo() + " 已完工，请验收");
                case CONFIRM -> {
                    if (t.assigneeId() != null) {
                        NotificationDao.insert(c, t.assigneeId(), ticketId, "CLOSED",
                                "报修人已确认关闭工单 " + t.ticketNo());
                    }
                }
                case REJECT -> NotificationDao.insert(c, t.assigneeId(), ticketId, "REJECTED",
                        "报修人驳回返工：" + note);
                case CANCEL -> {
                    for (User admin : UserDao.findByRole(c, Role.ADMIN)) {
                        NotificationDao.insert(c, admin.id(), ticketId, "CANCELLED",
                                "报修人已撤单：" + label);
                    }
                }
                case SUBMIT -> { }
            }

            TicketView updated = TicketDao.findById(c, ticketId);
            return buildDetail(c, actor, updated);
        });
    }

    // ---------- 催办（v1.2.1） ----------

    /**
     * 报修人催办：工单未结束才可；同一单 24h 内只能催一次。
     * 写一条 ticket_event（action=URGE，from=to=当前状态，不改状态/version）+ 通知管理员。
     */
    public static TicketDetailView urge(SessionUser actor, long ticketId, String noteParam) {
        String note = normalizeText(noteParam);
        if (note != null && note.length() > 500) throw ApiException.badRequest("催办说明最多 500 字");

        return Db.inTransaction(c -> {
            TicketView t = TicketDao.findById(c, ticketId);
            if (t == null) throw ApiException.notFound("工单不存在");
            if (actor.role() != Role.STUDENT || t.reporterId() != actor.id()) {
                throw ApiException.forbidden("只有报修人可以催办");
            }
            if (!TicketStatus.valueOf(t.status()).isOpen()) {
                throw new ApiException(409, "INVALID_STATE", "工单已结束，不能催办");
            }
            LocalDateTime last = TicketEventDao.findLastUrgeAt(c, ticketId);
            if (last != null && last.isAfter(LocalDateTime.now().minusHours(24))) {
                throw new ApiException(429, "TOO_MANY_REQUESTS", "24 小时内已催办过一次，请稍后再试");
            }

            TicketEventDao.insert(c, ticketId, actor.id(), "URGE", t.status(), t.status(), note);
            for (User admin : UserDao.findByRole(c, Role.ADMIN)) {
                NotificationDao.insert(c, admin.id(), ticketId, "URGED",
                        "催办：" + t.ticketNo() + " " + t.title()
                                + (note == null ? "" : "（" + note + "）"));
            }
            TicketView updated = TicketDao.findById(c, ticketId);
            return buildDetail(c, actor, updated);
        });
    }

    private static String normalizeText(String value) {
        if (value == null) return null;
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    // ---------- 参数解析小工具 ----------

    private static Boolean parseOptionalBoolean(String value, String name) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.equals("true") || v.equals("1")) return Boolean.TRUE;
        if (v.equals("false") || v.equals("0")) return Boolean.FALSE;
        throw ApiException.badRequest(name + " 取值非法（true/false）");
    }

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
