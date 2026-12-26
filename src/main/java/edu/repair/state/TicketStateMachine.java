package edu.repair.state;

import edu.repair.exception.ApiException;
import edu.repair.model.Role;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 工单状态机 —— 全项目唯一的状态迁移真相来源。
 *
 * 转换表（from + action → to）：
 *   PENDING      + ASSIGN   → ASSIGNED      （管理员）
 *   ASSIGNED     + REASSIGN → ASSIGNED      （管理员，换人）
 *   IN_PROGRESS  + REASSIGN → ASSIGNED      （管理员，换人）
 *   ASSIGNED     + ACCEPT   → IN_PROGRESS   （被派的那位维修工）
 *   IN_PROGRESS  + COMPLETE → COMPLETED     （被派的那位维修工）
 *   COMPLETED    + CONFIRM  → CLOSED        （该单报修人）
 *   COMPLETED    + REJECT   → IN_PROGRESS   （该单报修人，返工）
 *   PENDING      + CANCEL   → CANCELLED     （该单报修人）
 *   SUBMIT 只在创建工单时发生（由 TicketService.create 写 SUBMIT 事件），不在此表。
 *
 * 检查顺序：角色 → 归属 → 状态迁移。前两项不满足 → 403；状态不允许 → 409。
 */
public final class TicketStateMachine {
    private TicketStateMachine() {}

    private static final Map<TicketStatus, Map<TicketAction, TicketStatus>> TABLE =
            new EnumMap<>(TicketStatus.class);

    static {
        add(TicketStatus.PENDING, TicketAction.ASSIGN, TicketStatus.ASSIGNED);
        add(TicketStatus.ASSIGNED, TicketAction.REASSIGN, TicketStatus.ASSIGNED);
        add(TicketStatus.IN_PROGRESS, TicketAction.REASSIGN, TicketStatus.ASSIGNED);
        add(TicketStatus.ASSIGNED, TicketAction.ACCEPT, TicketStatus.IN_PROGRESS);
        add(TicketStatus.IN_PROGRESS, TicketAction.COMPLETE, TicketStatus.COMPLETED);
        add(TicketStatus.COMPLETED, TicketAction.CONFIRM, TicketStatus.CLOSED);
        add(TicketStatus.COMPLETED, TicketAction.REJECT, TicketStatus.IN_PROGRESS);
        add(TicketStatus.PENDING, TicketAction.CANCEL, TicketStatus.CANCELLED);
    }

    private static void add(TicketStatus from, TicketAction action, TicketStatus to) {
        TABLE.computeIfAbsent(from, k -> new EnumMap<>(TicketAction.class)).put(action, to);
    }

    /** 查表：合法返回目标状态，非法返回 null（不做角色/归属检查）。 */
    public static TicketStatus targetOf(TicketStatus from, TicketAction action) {
        if (from == null || action == null) return null;
        Map<TicketAction, TicketStatus> row = TABLE.get(from);
        return row == null ? null : row.get(action);
    }

    /** 角色是否允许执行该动作。 */
    public static boolean roleAllowed(TicketAction action, Role role) {
        return switch (action) {
            case ASSIGN, REASSIGN -> role == Role.ADMIN;
            case ACCEPT, COMPLETE -> role == Role.TECHNICIAN;
            case CONFIRM, REJECT, CANCEL -> role == Role.STUDENT;
            case SUBMIT -> role == Role.STUDENT;
        };
    }

    /**
     * 完整校验（角色 → 归属 → 状态）。通过返回目标状态，否则抛 ApiException。
     */
    public static TicketStatus check(TicketStatus from, TicketAction action, Role actorRole,
                                     long actorId, long reporterId, Long assigneeId) {
        if (action == null) throw ApiException.badRequest("action 不能为空");
        if (action == TicketAction.SUBMIT) {
            throw ApiException.badRequest("SUBMIT 只能在创建工单时发生");
        }
        if (!roleAllowed(action, actorRole)) {
            throw ApiException.forbidden(switch (action) {
                case ASSIGN, REASSIGN -> "只有管理员可以派单/改派";
                case ACCEPT, COMPLETE -> "只有维修工可以接单/完工";
                default -> "只有报修人可以确认/驳回/撤单";
            });
        }
        if (action == TicketAction.ACCEPT || action == TicketAction.COMPLETE) {
            if (assigneeId == null || assigneeId != actorId) {
                throw ApiException.forbidden("只能处理派给自己的工单");
            }
        } else if (action == TicketAction.CONFIRM || action == TicketAction.REJECT
                || action == TicketAction.CANCEL) {
            if (reporterId != actorId) {
                throw ApiException.forbidden("只能操作自己提交的工单");
            }
        }
        TicketStatus to = targetOf(from, action);
        if (to == null) {
            throw new ApiException(409, "INVALID_TRANSITION", "当前状态不允许该操作");
        }
        return to;
    }

    /** 当前用户在这张工单上「现在」可以做哪些动作（给前端画按钮）。 */
    public static List<TicketAction> allowedActions(TicketStatus from, Role actorRole, long actorId,
                                                    long reporterId, Long assigneeId) {
        List<TicketAction> out = new ArrayList<>();
        for (TicketAction action : TicketAction.values()) {
            if (action == TicketAction.SUBMIT) continue;
            if (roleAllowed(action, actorRole) && targetOf(from, action) != null
                    && ownershipOk(action, actorId, reporterId, assigneeId)) {
                out.add(action);
            }
        }
        return out;
    }

    private static boolean ownershipOk(TicketAction action, long actorId, long reporterId, Long assigneeId) {
        return switch (action) {
            case ACCEPT, COMPLETE -> assigneeId != null && assigneeId == actorId;
            case CONFIRM, REJECT, CANCEL -> reporterId == actorId;
            default -> true;
        };
    }
}
