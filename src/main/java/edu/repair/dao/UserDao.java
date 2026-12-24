package edu.repair.dao;

import edu.repair.model.Role;
import edu.repair.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** app_user 的数据访问：只做 SQL，业务判断不在这里。 */
public final class UserDao {
    private static final String COLUMNS =
            "id, username, password_hash, display_name, role, phone, enabled, created_at";

    private UserDao() {}

    public static User findByUsername(Connection c, String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM app_user WHERE username = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public static List<User> findAll(Connection c) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM app_user ORDER BY id";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            List<User> users = new ArrayList<>();
            while (rs.next()) {
                users.add(map(rs));
            }
            return users;
        }
    }

    public static List<User> findByRole(Connection c, Role role) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM app_user WHERE role = ? ORDER BY id";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                List<User> users = new ArrayList<>();
                while (rs.next()) {
                    users.add(map(rs));
                }
                return users;
            }
        }
    }

    public static User findById(Connection c, long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM app_user WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private static User map(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        LocalDateTime createdAt = ts == null ? null : ts.toLocalDateTime();
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")),
                rs.getString("phone"),
                rs.getBoolean("enabled"),
                createdAt);
    }
}
