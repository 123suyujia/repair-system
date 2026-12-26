package edu.repair.filter;

import edu.repair.dto.SessionUser;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志（R-23）：时间 | IP | 方法 | URI | 状态码 | 耗时 | 用户 | User-Agent
 * 追加写到 $CATALINA_BASE/logs/repair-operations.log。
 * 不记录请求体（避免把密码写进去）；写日志失败不影响请求。
 */
public class OperationLogFilter implements Filter {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        long start = System.currentTimeMillis();
        String user = "-";
        try {
            HttpSession session = req.getSession(false);
            if (session != null) {
                Object v = session.getAttribute(SessionUser.SESSION_KEY);
                if (v instanceof SessionUser su) user = su.username();
            }
            chain.doFilter(request, response);
        } finally {
            long ms = System.currentTimeMillis() - start;
            int status = 0;
            if (response instanceof HttpServletResponse http) status = http.getStatus();

            String qs = req.getQueryString();
            String uri = req.getRequestURI() + (qs == null ? "" : "?" + qs);
            String line = String.join(" | ",
                    LocalDateTime.now().format(TS),
                    req.getRemoteAddr(),
                    req.getMethod(),
                    sanitize(uri),
                    String.valueOf(status),
                    ms + "ms",
                    user,
                    sanitize(req.getHeader("User-Agent")));
            append(line);
        }
    }

    private static String sanitize(String s) {
        if (s == null) return "-";
        return s.replace("\r", " ").replace("\n", " ").replace("|", "/");
    }

    private static void append(String line) {
        try {
            Path dir = Paths.get(System.getProperty("catalina.base", "."), "logs");
            Files.createDirectories(dir);
            synchronized (OperationLogFilter.class) {
                Files.writeString(dir.resolve("repair-operations.log"),
                        line + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException ignore) {
            // 记日志失败不能影响业务
        }
    }
}
