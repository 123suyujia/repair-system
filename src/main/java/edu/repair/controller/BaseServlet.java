package edu.repair.controller;

import edu.repair.dto.SessionUser;
import edu.repair.exception.ApiException;
import edu.repair.exception.DbException;
import edu.repair.model.Role;
import edu.repair.util.Json;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * 所有 API Servlet 的基类：
 *  - 统一异常出口：ApiException → 对应 HTTP 状态 + JSON；未知异常 → 500。
 *  - 登录/角色守卫：requireLogin / requireRole。
 */
public abstract class BaseServlet extends HttpServlet {

    protected SessionUser currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionUser.SESSION_KEY);
        return (value instanceof SessionUser su) ? su : null;
    }

    protected SessionUser requireLogin(HttpServletRequest req) {
        SessionUser user = currentUser(req);
        if (user == null) {
            throw ApiException.unauthorized();
        }
        return user;
    }

    protected SessionUser requireRole(HttpServletRequest req, Role role) {
        SessionUser user = requireLogin(req);
        if (user.role() != role) {
            throw ApiException.forbidden("当前角色无权执行该操作");
        }
        return user;
    }

    protected void methodNotAllowed(HttpServletResponse resp, String allow) throws IOException {
        resp.setHeader("Allow", allow);
        Json.error(resp, 405, "METHOD_NOT_ALLOWED", "不支持的请求方法");
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            super.service(req, resp);
        } catch (ApiException e) {
            writeError(resp, e.httpStatus(), e.code(), e.getMessage());
        } catch (DbException e) {
            log("数据库访问失败", e);
            writeError(resp, 500, "INTERNAL_ERROR", "服务器内部错误");
        } catch (Exception e) {
            log("未处理的异常", e);
            writeError(resp, 500, "INTERNAL_ERROR", "服务器内部错误");
        }
    }

    private void writeError(HttpServletResponse resp, int status, String code, String message) throws IOException {
        if (!resp.isCommitted()) {
            Json.send(resp, status, code, message, null);
        }
    }
}
