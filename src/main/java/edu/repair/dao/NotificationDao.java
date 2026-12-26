package edu.repair.dao;

import edu.repair.dto.NotificationView;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** notification 表的读写：写入（D4 起）、列表/未读数/标记已读（D5）。 */
public final class NotificationDao {
    private NotificationDao() {}

    public static void insert(Connection c, long userId, Long ticketId, String type, String content)
            throws SQLException {
        String sql = "INSERT INTO notification (user_id, ticket_id, type, content, is_read, created_at) "
                + "VALUES (?, ?, ?, ?, 0, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            if (ticketId == null) {
                ps.setObject(2, null);
            } else {
                ps.setLong(2, ticketId);
            }
            ps.setString(3, type);
            if (content != null && content.length() > 500) {
                content = content.substring(0, 497) + "...";
            }
            ps.setString(4, content);
            ps.executeUpdate();
        }
    }

    public static List<NotificationView> findPage(Connection c, long userId, boolean unreadOnly,
                                                  int offset, int limit) throws SQLException {
        String sql = "SELECT n.id, n.ticket_id, n.type, n.content, n.is_read, n.created_at, "
                + "t.ticket_no, t.title AS ticket_title "
                + "FROM notification n LEFT JOIN ticket t ON t.id = n.ticket_id "
                + "WHERE n.user_id = ?"
                + (unreadOnly ? " AND n.is_read = 0" : "")
                + " ORDER BY n.id DESC LIMIT ? OFFSET ?";
        List<NotificationView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setInt(2, limit);
            ps.setInt(3, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long ticketRaw = rs.getLong("ticket_id");
                    Long ticketId = rs.wasNull() ? null : ticketRaw;
                    out.add(new NotificationView(
                            rs.getLong("id"),
                            ticketId,
                            rs.getString("ticket_no"),
                            rs.getString("ticket_title"),
                            rs.getString("type"),
                            rs.getString("content"),
                            rs.getBoolean("is_read"),
                            Time.text(toLdt(rs.getTimestamp("created_at")))));
                }
            }
        }
        return out;
    }

    public static long count(Connection c, long userId, boolean unreadOnly) throws SQLException {
        String sql = "SELECT COUNT(*) FROM notification WHERE user_id = ?"
                + (unreadOnly ? " AND is_read = 0" : "");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public static long countUnread(Connection c, long userId) throws SQLException {
        return count(c, userId, true);
    }

    /** @return 1=改了；0=不是你的通知或不存在（service 决定抛 404） */
    public static int markRead(Connection c, long id, long userId) throws SQLException {
        String sql = "UPDATE notification SET is_read = 1 WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, userId);
            return ps.executeUpdate();
        }
    }

    public static int markAllRead(Connection c, long userId) throws SQLException {
        String sql = "UPDATE notification SET is_read = 1 WHERE user_id = ? AND is_read = 0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    private static LocalDateTime toLdt(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
