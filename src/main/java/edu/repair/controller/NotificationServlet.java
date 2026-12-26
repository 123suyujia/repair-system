package edu.repair.controller;

import edu.repair.dto.NotificationPage;
import edu.repair.dto.SessionUser;
import edu.repair.service.NotificationService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 通知中心：
 *   GET  /api/notifications[?unread=true&page=&size=]  我的通知
 *   GET  /api/notifications/unread-count              未读数
 *   POST /api/notifications/{id}/read                 标记一条已读
 *   POST /api/notifications/read-all                  全部已读
 */
@WebServlet("/api/notifications/*")
public class NotificationServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo();

        if (path == null || "/".equals(path)) {
            NotificationPage page = NotificationService.page(me,
                    req.getParameter("unread"), req.getParameter("page"), req.getParameter("size"));
            Json.ok(resp, "查询成功", page.toJson());
            return;
        }
        if ("/unread-count".equals(path)) {
            long count = NotificationService.unreadCount(me);
            Json.ok(resp, "查询成功", "{\"count\":" + count + "}");
            return;
        }
        throw notFound();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();

        if ("/read-all".equals(path)) {
            int updated = NotificationService.markAllRead(me);
            Json.ok(resp, "操作成功", "{\"updated\":" + updated + "}");
            return;
        }

        Long id = parseReadPath(path);
        if (id == null) {
            throw notFound();
        }
        NotificationService.markRead(me, id);
        Json.ok(resp, "操作成功", "{\"id\":" + id + ",\"read\":true}");
    }

    /** /{id}/read → id；否则 null。 */
    private static Long parseReadPath(String path) {
        String s = path;
        if (s.startsWith("/")) s = s.substring(1);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        String[] parts = s.split("/");
        if (parts.length != 2 || !"read".equals(parts[1])) return null;
        try {
            long id = Long.parseLong(parts[0]);
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static edu.repair.exception.ApiException notFound() {
        return edu.repair.exception.ApiException.notFound("通知不存在");
    }
}
