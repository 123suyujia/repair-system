package edu.repair.dao;

import edu.repair.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** category 表的数据访问。 */
public final class CategoryDao {
    private CategoryDao() {}

    public static List<Category> findAllActive(Connection c) throws SQLException {
        String sql = "SELECT id, name, sort, active FROM category WHERE active = 1 ORDER BY sort, id";
        List<Category> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new Category(rs.getInt("id"), rs.getString("name"),
                        rs.getInt("sort"), rs.getBoolean("active")));
            }
        }
        return out;
    }

    public static Category findById(Connection c, int id) throws SQLException {
        String sql = "SELECT id, name, sort, active FROM category WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Category(rs.getInt("id"), rs.getString("name"),
                        rs.getInt("sort"), rs.getBoolean("active")) : null;
            }
        }
    }

    /** 在事务连接内，供创建工单时校验分类。 */
    public static Category findByIdOrNull(Connection c, int id) throws SQLException {
        return findById(c, id);
    }
}
