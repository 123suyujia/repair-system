package edu.repair.dao;

import edu.repair.dto.TicketEventView;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** ticket_event 时间线：写一条事件、按工单查全部事件。 */
public final class TicketEventDao {
    private TicketEventDao() {}

    public static void insert(Connection c, long ticketId, Long actorId, String action,
                              String fromStatus, String toStatus, String note) throws SQLException {
        String sql = "INSERT INTO ticket_event "
                + "(ticket_id, actor_id, action, from_status, to_status, note, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            if (actorId == null) {
                ps.setObject(2, null);
            } else {
                ps.setLong(2, actorId);
            }
            ps.setString(3, action);
            ps.setString(4, fromStatus);
            ps.setString(5, toStatus);
            ps.setString(6, note);
            ps.executeUpdate();
        }
    }

    /** 最近一次催办（URGE）的时间；没有则 null。 */
    public static java.time.LocalDateTime findLastUrgeAt(Connection c, long ticketId) throws SQLException {
        String sql = "SELECT MAX(created_at) FROM ticket_event WHERE ticket_id = ? AND action = 'URGE'";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return toLdt(rs.getTimestamp(1));
            }
        }
    }

    public static List<TicketEventView> findByTicket(Connection c, long ticketId) throws SQLException {
        String sql = "SELECT e.id, e.action, e.actor_id, u.display_name AS actor_name, "
                + "e.from_status, e.to_status, e.note, e.created_at "
                + "FROM ticket_event e LEFT JOIN app_user u ON u.id = e.actor_id "
                + "WHERE e.ticket_id = ? ORDER BY e.id";
        List<TicketEventView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long actorRaw = rs.getLong("actor_id");
                    Long actorId = rs.wasNull() ? null : actorRaw;
                    out.add(new TicketEventView(
                            rs.getLong("id"),
                            rs.getString("action"),
                            actorId,
                            rs.getString("actor_name"),
                            rs.getString("from_status"),
                            rs.getString("to_status"),
                            rs.getString("note"),
                            Time.text(toLdt(rs.getTimestamp("created_at")))));
                }
            }
        }
        return out;
    }

    private static LocalDateTime toLdt(java.sql.Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
