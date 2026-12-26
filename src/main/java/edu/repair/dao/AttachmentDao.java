package edu.repair.dao;

import edu.repair.dto.AttachmentView;
import edu.repair.model.Attachment;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** attachment 表：插入、按 id 查（内部）、按工单查视图、计数。 */
public final class AttachmentDao {
    private AttachmentDao() {}

    public static long insert(Connection c, long ticketId, String kind, String originalName,
                              String storedName, String contentType, long sizeBytes, long uploaderId,
                              String note) throws SQLException {
        String sql = "INSERT INTO attachment "
                + "(ticket_id, kind, original_name, stored_name, content_type, note, size_bytes, uploader_id, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, ticketId);
            ps.setString(2, kind);
            ps.setString(3, originalName);
            ps.setString(4, storedName);
            ps.setString(5, contentType);
            ps.setString(6, note);
            ps.setLong(7, sizeBytes);
            ps.setLong(8, uploaderId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }
        throw new SQLException("插入附件失败：没有拿到自增主键");
    }

    public static Attachment findById(Connection c, long id) throws SQLException {
        String sql = "SELECT id, ticket_id, kind, original_name, stored_name, content_type, size_bytes, "
                + "uploader_id, created_at FROM attachment WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Attachment(rs.getLong("id"), rs.getLong("ticket_id"), rs.getString("kind"),
                        rs.getString("original_name"), rs.getString("stored_name"),
                        rs.getString("content_type"), rs.getLong("size_bytes"),
                        rs.getLong("uploader_id"), toLdt(rs.getTimestamp("created_at")));
            }
        }
    }

    public static List<AttachmentView> findByTicket(Connection c, long ticketId) throws SQLException {
        String sql = "SELECT a.id, a.ticket_id, a.kind, a.original_name, a.content_type, a.note, a.size_bytes, "
                + "a.created_at, u.display_name AS uploader_name "
                + "FROM attachment a LEFT JOIN app_user u ON u.id = a.uploader_id "
                + "WHERE a.ticket_id = ? ORDER BY a.id";
        List<AttachmentView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new AttachmentView(rs.getLong("id"), rs.getLong("ticket_id"),
                            rs.getString("kind"), rs.getString("original_name"),
                            rs.getString("content_type"), rs.getLong("size_bytes"),
                            rs.getString("uploader_name"), Time.text(toLdt(rs.getTimestamp("created_at"))),
                            rs.getString("note")));
                }
            }
        }
        return out;
    }

    public static int countByTicketKind(Connection c, long ticketId, String kind) throws SQLException {
        String sql = "SELECT COUNT(*) FROM attachment WHERE ticket_id = ? AND kind = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            ps.setString(2, kind);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static LocalDateTime toLdt(java.sql.Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
