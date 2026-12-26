package edu.repair.dao;

import edu.repair.dto.StatsOverview;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 看板统计 SQL：聚合、分类分布、高频故障（同地点+同分类 7 天内 >=3 单）。 */
public final class StatsDao {
    private StatsDao() {}

    /** 一次聚合查询的结果。 */
    public record Aggregate(long total, long pending, long assigned, long inProgress, long completed,
                            long closed, long cancelled, long overdue, Double mttrHours,
                            long slaEvaluated, long slaMet, Double satisfactionAvg, long satisfactionCount) {}

    private static String scopeCondition(TicketDao.Scope scope) {
        if (scope == TicketDao.Scope.REPORTER) return " AND t.reporter_id = ?";
        if (scope == TicketDao.Scope.ASSIGNEE) return " AND t.assignee_id = ?";
        if (scope == TicketDao.Scope.BUILDING) return " AND t.building = ?";
        return "";
    }

    private static void bindScope(PreparedStatement ps, TicketDao.Scope scope, long userId, String building)
            throws SQLException {
        if (scope == TicketDao.Scope.REPORTER || scope == TicketDao.Scope.ASSIGNEE) {
            ps.setLong(1, userId);
        } else if (scope == TicketDao.Scope.BUILDING) {
            ps.setString(1, building);
        }
    }

    public static Aggregate aggregate(Connection c, TicketDao.Scope scope, long userId, String building) throws SQLException {
        String where = scopeCondition(scope);
        String sql = "SELECT COUNT(*) AS total, "
                + "COUNT(CASE WHEN status='PENDING' THEN 1 END) AS pending, "
                + "COUNT(CASE WHEN status='ASSIGNED' THEN 1 END) AS assigned, "
                + "COUNT(CASE WHEN status='IN_PROGRESS' THEN 1 END) AS in_progress, "
                + "COUNT(CASE WHEN status='COMPLETED' THEN 1 END) AS completed, "
                + "COUNT(CASE WHEN status='CLOSED' THEN 1 END) AS closed, "
                + "COUNT(CASE WHEN status='CANCELLED' THEN 1 END) AS cancelled, "
                + "COUNT(CASE WHEN due_at < NOW() AND status NOT IN ('CLOSED','CANCELLED') THEN 1 END) AS overdue, "
                + "AVG(CASE WHEN completed_at IS NOT NULL THEN TIMESTAMPDIFF(SECOND, created_at, completed_at) / 3600.0 END) AS mttr_hours, "
                + "COUNT(completed_at) AS sla_evaluated, "
                + "COUNT(CASE WHEN completed_at IS NOT NULL AND completed_at <= due_at THEN 1 END) AS sla_met, "
                + "AVG(rating) AS satisfaction_avg, "
                + "COUNT(rating) AS satisfaction_count "
                + "FROM ticket t WHERE 1=1" + where;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bindScope(ps, scope, userId, building);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Aggregate(
                        rs.getLong("total"), rs.getLong("pending"), rs.getLong("assigned"),
                        rs.getLong("in_progress"), rs.getLong("completed"), rs.getLong("closed"),
                        rs.getLong("cancelled"), rs.getLong("overdue"), nullableDouble(rs, "mttr_hours"),
                        rs.getLong("sla_evaluated"), rs.getLong("sla_met"),
                        nullableDouble(rs, "satisfaction_avg"), rs.getLong("satisfaction_count"));
            }
        }
    }

    public static List<StatsOverview.CategoryCount> byCategory(Connection c, TicketDao.Scope scope, long userId, String building)
            throws SQLException {
        String where = scopeCondition(scope);
        String sql = "SELECT t.category_id, c.name, COUNT(*) AS cnt "
                + "FROM ticket t LEFT JOIN category c ON c.id = t.category_id "
                + "WHERE 1=1" + where + " GROUP BY t.category_id, c.name ORDER BY cnt DESC, t.category_id";
        List<StatsOverview.CategoryCount> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bindScope(ps, scope, userId, building);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new StatsOverview.CategoryCount(rs.getInt("category_id"), rs.getString("name"),
                            rs.getLong("cnt")));
                }
            }
        }
        return out;
    }

    /** 同地点 + 同分类，近 7 天 >= 3 单（不含已取消） → 高频故障提示。 */
    public static List<StatsOverview.Hotspot> highFrequency(Connection c, TicketDao.Scope scope, long userId, String building)
            throws SQLException {
        String where = scopeCondition(scope);
        String sql = "SELECT t.location, t.category_id, c.name AS category_name, COUNT(*) AS cnt, MAX(t.id) AS latest "
                + "FROM ticket t LEFT JOIN category c ON c.id = t.category_id "
                + "WHERE t.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY) "
                + "AND t.status <> 'CANCELLED'" + where
                + " GROUP BY t.location, t.category_id, c.name HAVING cnt >= 3 "
                + "ORDER BY cnt DESC, t.location LIMIT 20";
        List<StatsOverview.Hotspot> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bindScope(ps, scope, userId, building);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long latestRaw = rs.getLong("latest");
                    Long latest = rs.wasNull() ? null : latestRaw;
                    out.add(new StatsOverview.Hotspot(rs.getString("location"), rs.getInt("category_id"),
                            rs.getString("category_name"), rs.getLong("cnt"), latest));
                }
            }
        }
        return out;
    }

    /** Top5 高发地点（当前 scope 内，按工单数降序；含取消）。 */
    public static List<StatsOverview.LocationCount> topLocations(Connection c, TicketDao.Scope scope,
                                                                  long userId, String building) throws SQLException {
        String where = scopeCondition(scope);
        String sql = "SELECT t.location, COUNT(*) AS cnt FROM ticket t WHERE 1=1" + where
                + " GROUP BY t.location ORDER BY cnt DESC, t.location ASC LIMIT 5";
        List<StatsOverview.LocationCount> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bindScope(ps, scope, userId, building);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new StatsOverview.LocationCount(rs.getString("location"), rs.getLong("cnt")));
            }
        }
        return out;
    }

    /** 近 6 个月逐月工单数（含 0 的月份；按 created_at，scope 内）。 */
    public static List<StatsOverview.MonthCount> monthlyTrend(Connection c, TicketDao.Scope scope,
                                                               long userId, String building) throws SQLException {
        String where = scopeCondition(scope);
        String sql = "SELECT DATE_FORMAT(t.created_at, '%Y-%m') AS ym, COUNT(*) AS cnt "
                + "FROM ticket t WHERE t.created_at >= DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 5 MONTH), '%Y-%m-01')"
                + where + " GROUP BY DATE_FORMAT(t.created_at, '%Y-%m')";
        Map<String, Long> counts = new java.util.HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bindScope(ps, scope, userId, building);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) counts.put(rs.getString("ym"), rs.getLong("cnt"));
            }
        }
        List<StatsOverview.MonthCount> out = new ArrayList<>();
        java.time.YearMonth now = java.time.YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            String k = now.minusMonths(i).toString();
            out.add(new StatsOverview.MonthCount(k, counts.getOrDefault(k, 0L)));
        }
        return out;
    }

    private static Double nullableDouble(ResultSet rs, String col) throws SQLException {
        Object o = rs.getObject(col);
        return o == null ? null : ((Number) o).doubleValue();
    }
}
