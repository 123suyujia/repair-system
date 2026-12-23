package edu.repair.exception;

/** 数据库基础设施异常（连接失败 / SQL 执行失败）。由 Service 层转成 500。 */
public class DbException extends RuntimeException {
    public DbException(String message, Throwable cause) {
        super(message, cause);
    }

    public DbException(String message) {
        super(message);
    }
}
