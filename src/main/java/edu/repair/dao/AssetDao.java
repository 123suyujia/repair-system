package edu.repair.dao;

import edu.repair.dto.AssetView;
import edu.repair.util.Time;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** asset 表：列表（keyword/building/category/status 过滤）、详情视图、新增、修改。 */
public final class AssetDao {
    private AssetDao() {}

    private static final String SELECT = "SELECT a.id, a.code, a.name, a.category_id, c.name AS category_name, "
            + "a.building, a.location, a.status, a.note, a.created_at, "
            + "(SELECT COUNT(*) FROM ticket t WHERE t.asset_id = a.id "
            + "  AND t.status NOT IN ('CLOSED','CANCELLED')) AS open_count "
            + "FROM asset a LEFT JOIN category c ON c.id = a.category_id ";

    public static AssetView findById(Connection c, long id) throws SQLException {
        String sql = SELECT + "WHERE a.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public static AssetView findByCode(Connection c, String code) throws SQLException {
        String sql = SELECT + "WHERE a.code = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public static boolean existsCode(Connection c, String code) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM asset WHERE code = ?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void appendWhere(StringBuilder sql, List<Object> args, String keyword,
                                    String building, Integer categoryId, String status) {
        sql.append(" WHERE 1=1");
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (a.code LIKE ? OR a.name LIKE ? OR a.location LIKE ? OR a.note LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like); args.add(like); args.add(like); args.add(like);
        }
        if (building != null && !building.isBlank()) {
            sql.append(" AND a.building = ?");
            args.add(building);
        }
        if (categoryId != null) {
            sql.append(" AND a.category_id = ?");
            args.add(categoryId);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND a.status = ?");
            args.add(status);
        }
    }

    public static long count(Connection c, String keyword, String building, Integer categoryId, String status)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM asset a");
        List<Object> args = new ArrayList<>();
        appendWhere(sql, args, keyword, building, categoryId, status);
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public static List<AssetView> findPage(Connection c, String keyword, String building,
                                           Integer categoryId, String status, int offset, int limit)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT);
        List<Object> args = new ArrayList<>();
        appendWhere(sql, args, keyword, building, categoryId, status);
        sql.append(" ORDER BY a.id LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);

        List<AssetView> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public static long insert(Connection c, String code, String name, int categoryId, String building,
                              String location, String status, String note) throws SQLException {
        String sql = "INSERT INTO asset (code, name, category_id, building, location, status, note, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, code);
            ps.setString(2, name);
            ps.setInt(3, categoryId);
            ps.setString(4, building);
            ps.setString(5, location);
            ps.setString(6, status);
            ps.setString(7, note);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }
        throw new SQLException("插入资产失败：没有拿到自增主键");
    }

    /** 修改（code 不可改）。 */
    public static int update(Connection c, long id, String name, int categoryId, String building,
                             String location, String status, String note) throws SQLException {
        String sql = "UPDATE asset SET name = ?, category_id = ?, building = ?, location = ?, "
                + "status = ?, note = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, categoryId);
            ps.setString(3, building);
            ps.setString(4, location);
            ps.setString(5, status);
            ps.setString(6, note);
            ps.setLong(7, id);
            return ps.executeUpdate();
        }
    }

    private static void bind(PreparedStatement ps, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
    }

    private static AssetView map(ResultSet rs) throws SQLException {
        return new AssetView(
                rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                rs.getInt("category_id"), rs.getString("category_name"),
                rs.getString("building"), rs.getString("location"), rs.getString("status"),
                rs.getString("note"), Time.text(rs.getTimestamp("created_at").toLocalDateTime()),
                rs.getLong("open_count"));
    }
}
