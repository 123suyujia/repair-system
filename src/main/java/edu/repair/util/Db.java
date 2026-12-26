package edu.repair.util;

import edu.repair.exception.DbException;
import org.apache.tomcat.jdbc.pool.DataSource;
import org.apache.tomcat.jdbc.pool.PoolProperties;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 数据库连接工具。连接参数取自 Tomcat 进程环境变量：
 * REPAIR_DB_URL / REPAIR_DB_USER / REPAIR_DB_PASSWORD。
 * 用 Tomcat JDBC 连接池（初始 2 / 最大 20 / 等待最多 3s）；需要事务时用 inTransaction。
 * 多学生并发时不会每次请求都新建 MySQL 连接（MySQL 默认 max_connections 151）。
 */
public final class Db {
    private static final String ENV_URL = "REPAIR_DB_URL";
    private static final String ENV_USER = "REPAIR_DB_USER";
    private static final String ENV_PASSWORD = "REPAIR_DB_PASSWORD";

    static {
        try {
            // Tomcat 的 WebappClassLoader 下 DriverManager 不会自动发现驱动的 SPI，
            // 必须显式加载一次（与实验一 CourseDao 的做法一致）。
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private Db() {}

    private static volatile DataSource dataSource;

    private static DataSource dataSource() throws SQLException {
        DataSource ds = dataSource;
        if (ds != null) return ds;
        synchronized (Db.class) {
            if (dataSource == null) {
                String url = System.getenv(ENV_URL);
                String user = System.getenv(ENV_USER);
                String password = System.getenv(ENV_PASSWORD);
                if (url == null || url.isBlank()) {
                    throw new SQLException("缺少数据库连接配置 " + ENV_URL);
                }
                PoolProperties p = new PoolProperties();
                p.setUrl(url);
                p.setUsername(user);
                p.setPassword(password);
                p.setDriverClassName("com.mysql.cj.jdbc.Driver");
                p.setInitialSize(2);
                p.setMinIdle(2);
                p.setMaxIdle(10);
                p.setMaxActive(20);
                p.setMaxWait(3000);
                p.setValidationQuery("SELECT 1");
                p.setTestWhileIdle(true);
                p.setTimeBetweenEvictionRunsMillis(30000);
                p.setMinEvictableIdleTimeMillis(60000);
                p.setRemoveAbandoned(true);
                p.setRemoveAbandonedTimeout(60);
                p.setLogAbandoned(false);
                p.setJmxEnabled(false);
                p.setFairQueue(true);
                p.setName("repair-pool");
                dataSource = new DataSource(p);
            }
            return dataSource;
        }
    }

    /** 应用停止时由 DbPoolListener 调用，关闭连接池。 */
    public static void closePool() {
        synchronized (Db.class) {
            DataSource ds = dataSource;
            if (ds != null) {
                ds.close();
                dataSource = null;
            }
        }
    }

    public static Connection getConnection() throws SQLException {
        return dataSource().getConnection();
    }

    /** 最近一次 ping 失败的异常信息（诊断用，health 接口返回）。 */
    private static volatile String lastError = null;

    /** 健康检查用：连一下数据库，失败只返回 false，不抛异常。 */
    public static boolean ping() {
        try (Connection c = getConnection(); Statement s = c.createStatement()) {
            s.execute("SELECT 1");
            lastError = null;
            return true;
        } catch (Exception e) {
            lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
            System.err.println("[repair] database ping failed: " + lastError);
            return false;
        }
    }

    public static String lastError() {
        return lastError;
    }

    public static boolean configured() {
        String url = System.getenv(ENV_URL);
        return url != null && !url.isBlank();
    }

    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection connection) throws SQLException;
    }

    /** 在一条连接上执行（不手动管理事务，适合单条查询）。 */
    public static <T> T inConnection(SqlFunction<T> work) {
        try (Connection c = getConnection()) {
            return work.apply(c);
        } catch (SQLException e) {
            throw new DbException("数据库访问失败", e);
        }
    }

    private static void rollbackQuietly(Connection c) {
        try {
            c.rollback();
        } catch (SQLException ignore) {
            // 回滚失败不覆盖原始异常
        }
    }

    /**
     * 事务模板：work 正常结束则 commit；抛异常则 rollback。
     * 「改状态 + 写事件 + 写通知」这类多写操作必须走这里。
     */
    public static <T> T inTransaction(SqlFunction<T> work) {
        try (Connection c = getConnection()) {
            boolean originalAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T result = work.apply(c);
                c.commit();
                return result;
            } catch (SQLException e) {
                rollbackQuietly(c);
                throw new DbException("数据库事务失败", e);
            } catch (RuntimeException e) {
                rollbackQuietly(c);
                throw e;
            } finally {
                try {
                    c.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignore) {
                    // ignore
                }
            }
        } catch (SQLException e) {
            throw new DbException("数据库事务失败", e);
        }
    }
}
