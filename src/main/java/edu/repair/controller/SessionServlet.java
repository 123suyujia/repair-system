package edu.repair.controller;

import edu.repair.dto.SessionUser;
import edu.repair.model.User;
import edu.repair.service.AuthService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * 会话接口（REST 风格，资源 = session）：
 *   POST   /api/sessions            登录 → 201
 *   GET    /api/sessions/current    当前用户 → 200
 *   DELETE /api/sessions/current    退出 → 204
 */
@WebServlet(urlPatterns = {"/api/sessions", "/api/sessions/current"})
public class SessionServlet extends BaseServlet {
    private static final String PATH_SESSIONS = "/api/sessions";
    private static final String PATH_CURRENT = "/api/sessions/current";
    private static final int SESSION_TIMEOUT_SECONDS = 30 * 60; // 30 分钟

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!PATH_SESSIONS.equals(req.getServletPath())) {
            methodNotAllowed(resp, "GET, DELETE");
            return;
        }
        String username = req.getParameter("username");
        String password = req.getParameter("password");
        User user = AuthService.login(username, password);

        // 防会话固定：登录成功后作废旧会话，再发一个新的
        HttpSession old = req.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = req.getSession(true);
        session.setAttribute(SessionUser.SESSION_KEY, SessionUser.from(user));
        session.setMaxInactiveInterval(SESSION_TIMEOUT_SECONDS);

        resp.setHeader("Location", req.getContextPath() + PATH_CURRENT);
        Json.send(resp, 201, "SUCCESS", "登录成功", SessionUser.from(user).toJson());
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!PATH_CURRENT.equals(req.getServletPath())) {
            methodNotAllowed(resp, "POST");
            return;
        }
        SessionUser me = requireLogin(req);
        Json.ok(resp, "当前用户", me.toJson());
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!PATH_CURRENT.equals(req.getServletPath())) {
            methodNotAllowed(resp, "POST, GET");
            return;
        }
        requireLogin(req);
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
}
