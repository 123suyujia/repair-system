package edu.repair.dao;

import edu.repair.dto.MaintenancePlanView;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** maintenance_plan：列表（filter overdue/soon/due/all）、新增、标记完成。 */
public final class MaintenancePlanDao {
    private MaintenancePlanDao() {}

    private static final String SELECT = "SELECT p.id, p.asset_id, a.code AS asset_code, a.name AS asset_name, "
            + "a.building, p.title, p.cycle_days, p.last_done_at, p.next_due_at, p.enabled, "
            + "CASE WHEN p.next_due_at IS NOT NULL AND p.next_due_at < NOW() THEN 'OVERDUE' "
            + "WHEN p.next_due_at IS NOT NULL AND p.next_due_at <= DATE_ADD(NOW(), INTERVAL 7 DAY) THEN 'DUE_SOON' "
            + "ELSE 'OK' END AS due_state "
            + "FROM maintenance_plan p JOIN asset a ON a.id = p.asset_id ";

    private static void appendFilter(StringBuilder sql, String filter) {
        if ("overdue".equals(filter)) {
            sql.append(" AND p.next_due_at < NOW()");
        } else if ("soon".equals(filter)) {
            sql.append(" AND p.next_due_at >= NOW() AND p.next_due_at <= DATE_ADD(NOW(), INTERVAL 7 DAY)");
        } else if ("due".equals(filter)) {
            sql.append(" AND p.next_due_at <= DATE_ADD(NOW(), INTERVAL 7 DAY)");
        }
    }

    public static long count(Connection c, String filter) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM maintenance_plan p WHERE 1=1");
        appendFilter(sql, filter);
        try (PreparedStatement ps = c.prepareStatement(sql.toString()); ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    public static List<MaintenancePlanView> findPage(Connection c, String filter, int offset, int limit)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1");
        appendFilter(sql, filter);
        sql.append(" ORDER BY (p.next_due_at IS NULL), p.next_due_at ASC, p.id ASC LIMIT ? OFFSET ?");
        List<MaintenancePlanView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            ps.setInt(1, limit);
            ps.setInt(2, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public static MaintenancePlanView findById(Connection c, long id) throws SQLException {
        String sql = SELECT + "WHERE p.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public static long insert(Connection c, long assetId, String title, int cycleDays) throws SQLException {
        String sql = "INSERT INTO maintenance_plan (asset_id, title, cycle_days, last_done_at, next_due_at, enabled, created_at) "
                + "VALUES (?, ?, ?, NULL, DATE_ADD(NOW(), INTERVAL ? DAY), 1, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, assetId);
            ps.setString(2, title);
            ps.setInt(3, cycleDays);
            ps.setInt(4, cycleDays);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }
        throw new SQLException("插入保养计划失败：没有拿到自增主键");
    }

    /** 标记完成：last_done=NOW()，next_due = NOW() + 自己的 cycle_days。 */
    public static int markDone(Connection c, long id) throws SQLException {
        String sql = "UPDATE maintenance_plan SET last_done_at = NOW(), "
                + "next_due_at = DATE_ADD(NOW(), INTERVAL cycle_days DAY) WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    private static MaintenancePlanView map(ResultSet rs) throws SQLException {
        return new MaintenancePlanView(
                rs.getLong("id"), rs.getLong("asset_id"), rs.getString("asset_code"), rs.getString("asset_name"),
                rs.getString("building"), rs.getString("title"), rs.getInt("cycle_days"),
                Time.text(rs.getTimestamp("last_done_at") == null ? null : rs.getTimestamp("last_done_at").toLocalDateTime()),
                Time.text(rs.getTimestamp("next_due_at") == null ? null : rs.getTimestamp("next_due_at").toLocalDateTime()),
                rs.getBoolean("enabled"), rs.getString("due_state"));
    }
}
