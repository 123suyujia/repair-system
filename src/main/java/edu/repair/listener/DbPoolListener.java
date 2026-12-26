package edu.repair.listener;

import edu.repair.util.Db;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/** 应用卸载/停止时关闭 Tomcat JDBC 连接池，避免线程/连接泄漏。 */
@WebListener
public class DbPoolListener implements ServletContextListener {
    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        Db.closePool();
    }
}
