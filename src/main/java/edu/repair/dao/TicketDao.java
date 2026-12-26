package edu.repair.dao;

import edu.repair.dto.TicketView;
import edu.repair.state.TicketStatus;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** ticket 表的数据访问：查询（带分类/用户姓名）、分页、创建。 */
public final class TicketDao {
    private TicketDao() {}

    /** 列表的可见范围：ALL=管理员；REPORTER=学生只看自己的；ASSIGNEE=维修工只看派给自己的。 */
    public enum Scope { ALL, REPORTER, ASSIGNEE, BUILDING }

    private static final String SELECT_COLS =
            "t.id, t.ticket_no, t.title, t.description, t.category_id, c.name AS category_name, "
          + "t.location, t.building, t.asset_id, ast.code AS asset_code, ast.name AS asset_name, t.reporter_id, r.display_name AS reporter_name, "
          + "t.assignee_id, a.display_name AS assignee_name, "
          + "t.priority, t.status, t.version, t.due_at, t.preferred_at, t.accepted_at, t.completed_at, t.closed_at, "
          + "t.completion_note, t.rating, t.rating_comment, t.created_at, t.updated_at ";

    private static final String FROM_JOIN =
            " FROM ticket t "
          + "LEFT JOIN category c ON c.id = t.category_id "
          + "LEFT JOIN app_user r ON r.id = t.reporter_id "
          + "LEFT JOIN app_user a ON a.id = t.assignee_id "
          + "LEFT JOIN asset ast ON ast.id = t.asset_id ";

    public static TicketView findById(Connection c, long id) throws SQLException {
        String sql = "SELECT " + SELECT_COLS + FROM_JOIN + " WHERE t.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapView(rs) : null;
            }
        }
    }

    public static long count(Connection c, Scope scope, long userId, String building, TicketStatus status,
                             Integer categoryId, String keyword, Boolean overdue) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) " + FROM_JOIN);
        List<Object> args = new ArrayList<>();
        appendWhere(sql, args, scope, userId, building, status, categoryId, keyword, overdue);
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public static List<TicketView> findPage(Connection c, Scope scope, long userId, String building,
                                            TicketStatus status, Integer categoryId, String keyword,
                                            Boolean overdue, int offset, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLS + FROM_JOIN);
        List<Object> args = new ArrayList<>();
        appendWhere(sql, args, scope, userId, building, status, categoryId, keyword, overdue);
        sql.append(" ORDER BY t.created_at DESC, t.id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);

        List<TicketView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapView(rs));
                }
            }
        }
        return out;
    }

    private static void appendWhere(StringBuilder sql, List<Object> args, Scope scope, long userId, String building,
                                    TicketStatus status, Integer categoryId, String keyword, Boolean overdue) {
        sql.append(" WHERE 1=1");
        if (scope == Scope.REPORTER) {
            sql.append(" AND t.reporter_id = ?");
            args.add(userId);
        } else if (scope == Scope.ASSIGNEE) {
            sql.append(" AND t.assignee_id = ?");
            args.add(userId);
        } else if (scope == Scope.BUILDING) {
            sql.append(" AND t.building = ?");
            args.add(building);
        }
        if (status != null) {
            sql.append(" AND t.status = ?");
            args.add(status.name());
        }
        if (categoryId != null) {
            sql.append(" AND t.category_id = ?");
            args.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (t.title LIKE ? OR t.description LIKE ? OR t.location LIKE ? OR t.ticket_no LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (overdue != null) {
            if (overdue) {
                sql.append(" AND t.due_at < NOW() AND t.status NOT IN ('CLOSED','CANCELLED')");
            } else {
                sql.append(" AND (t.due_at >= NOW() OR t.status IN ('CLOSED','CANCELLED'))");
            }
        }
    }

    private static void bind(PreparedStatement ps, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) {
            ps.setObject(i + 1, args.get(i));
        }
    }

    /**
     * 插入新工单（状态 PENDING、version 0），created_at/updated_at 用 NOW()。
     * @return 新工单 id
     */
    public static long insert(Connection c, String ticketNo, String title, String description,
                              int categoryId, String location, String building, Long assetId,
                              long reporterId, String priority, String status, int version,
                              LocalDateTime dueAt, LocalDateTime preferredAt) throws SQLException {
        String sql = "INSERT INTO ticket "
                + "(ticket_no, title, description, category_id, location, building, asset_id, reporter_id, assignee_id, "
                + " priority, status, version, due_at, preferred_at, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, NOW(), NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, ticketNo);
            ps.setString(2, title);
            ps.setString(3, description);
            ps.setInt(4, categoryId);
            ps.setString(5, location);
            ps.setString(6, building);
            ps.setObject(7, assetId);
            ps.setLong(8, reporterId);
            ps.setString(9, priority);
            ps.setString(10, status);
            ps.setInt(11, version);
            ps.setObject(12, dueAt);
            ps.setObject(13, preferredAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("插入工单失败：没有拿到自增主键");
    }

    // ---------- 状态流转：条件更新（乐观锁 WHERE status=? AND version=?） ----------

    private static int execUpdate(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps.executeUpdate();
        }
    }

    /** ASSIGN / REASSIGN：改 assignee、清空 accepted_at（新人要重新接单）。 */
    public static int assign(Connection c, long id, TicketStatus expectedStatus, int expectedVersion,
                             long assigneeId) throws SQLException {
        String sql = "UPDATE ticket SET status = ?, assignee_id = ?, accepted_at = NULL, "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, TicketStatus.ASSIGNED.name(), assigneeId, id,
                expectedStatus.name(), expectedVersion);
    }

    /** ACCEPT：ASSIGNED → IN_PROGRESS，记 accepted_at。 */
    public static int accept(Connection c, long id, TicketStatus expectedStatus, int expectedVersion)
            throws SQLException {
        String sql = "UPDATE ticket SET status = 'IN_PROGRESS', accepted_at = NOW(), "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, id, expectedStatus.name(), expectedVersion);
    }

    /** COMPLETE：IN_PROGRESS → COMPLETED，记完成时间 + 处理说明。 */
    public static int complete(Connection c, long id, TicketStatus expectedStatus, int expectedVersion,
                               String completionNote) throws SQLException {
        String sql = "UPDATE ticket SET status = 'COMPLETED', completed_at = NOW(), completion_note = ?, "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, completionNote, id, expectedStatus.name(), expectedVersion);
    }

    /** CONFIRM：COMPLETED → CLOSED，记关闭时间 + 可选评分/评价。 */
    public static int confirm(Connection c, long id, TicketStatus expectedStatus, int expectedVersion,
                              Integer rating, String ratingComment) throws SQLException {
        String sql = "UPDATE ticket SET status = 'CLOSED', closed_at = NOW(), rating = ?, rating_comment = ?, "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, rating, ratingComment, id, expectedStatus.name(), expectedVersion);
    }

    /** REJECT：COMPLETED → IN_PROGRESS；清掉上一轮的完成时间/完工说明（返工）。 */
    public static int reject(Connection c, long id, TicketStatus expectedStatus, int expectedVersion)
            throws SQLException {
        String sql = "UPDATE ticket SET status = 'IN_PROGRESS', completed_at = NULL, completion_note = NULL, "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, id, expectedStatus.name(), expectedVersion);
    }

    /** CANCEL：PENDING → CANCELLED，closed_at 记终态时间。 */
    public static int cancel(Connection c, long id, TicketStatus expectedStatus, int expectedVersion)
            throws SQLException {
        String sql = "UPDATE ticket SET status = 'CANCELLED', closed_at = NOW(), "
                + "version = version + 1, updated_at = NOW() "
                + "WHERE id = ? AND status = ? AND version = ?";
        return execUpdate(c, sql, id, expectedStatus.name(), expectedVersion);
    }

    /** 工单创建后（拿到自增 id）写入正式单号 R<日期>-<id 补零>。id 唯一 → 并发安全。 */
    public static int updateTicketNo(Connection c, long id, String ticketNo) throws SQLException {
        return execUpdate(c, "UPDATE ticket SET ticket_no = ? WHERE id = ?", ticketNo, id);
    }

    /** 某资产的历史工单（服务层会按当前用户过滤可见性）。 */
    public static List<TicketView> findByAsset(Connection c, long assetId) throws SQLException {
        String sql = "SELECT " + SELECT_COLS + FROM_JOIN + " WHERE t.asset_id = ? "
                + "ORDER BY t.created_at DESC, t.id DESC";
        List<TicketView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, assetId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapView(rs));
            }
        }
        return out;
    }

    private static TicketView mapView(ResultSet rs) throws SQLException {
        TicketStatus status = TicketStatus.valueOf(rs.getString("status"));
        LocalDateTime due = toLdt(rs.getTimestamp("due_at"));

        long assigneeRaw = rs.getLong("assignee_id");
        Long assigneeId = rs.wasNull() ? null : assigneeRaw;

        long assetRaw = rs.getLong("asset_id");
        Long assetId = rs.wasNull() ? null : assetRaw;

        Integer rating = null;
        Object ratingObj = rs.getObject("rating");
        if (ratingObj != null) {
            rating = ((Number) ratingObj).intValue();
        }

        boolean overdue = due != null
                && LocalDateTime.now().isAfter(due)
                && status != TicketStatus.CLOSED && status != TicketStatus.CANCELLED;

        return new TicketView(
                rs.getLong("id"),
                rs.getString("ticket_no"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getInt("category_id"),
                rs.getString("category_name"),
                rs.getString("location"),
                rs.getString("building"),
                assetId,
                rs.getString("asset_code"),
                rs.getString("asset_name"),
                rs.getLong("reporter_id"),
                rs.getString("reporter_name"),
                assigneeId,
                rs.getString("assignee_name"),
                rs.getString("priority"),
                status.name(),
                rs.getInt("version"),
                Time.text(due),
                Time.text(toLdt(rs.getTimestamp("preferred_at"))),
                Time.text(toLdt(rs.getTimestamp("accepted_at"))),
                Time.text(toLdt(rs.getTimestamp("completed_at"))),
                Time.text(toLdt(rs.getTimestamp("closed_at"))),
                rs.getString("completion_note"),
                rating,
                rs.getString("rating_comment"),
                Time.text(toLdt(rs.getTimestamp("created_at"))),
                Time.text(toLdt(rs.getTimestamp("updated_at"))),
                overdue);
    }

    private static LocalDateTime toLdt(java.sql.Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
