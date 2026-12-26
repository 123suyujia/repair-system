package edu.repair.controller;

import edu.repair.dto.SessionUser;
import edu.repair.model.Role;
import edu.repair.service.AuditLogService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /api/audit-logs?keyword=&page=&size= — 操作日志（仅 ADMIN）。 */
@WebServlet("/api/audit-logs")
public class AuditLogServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireRole(req, Role.ADMIN);
        String data = AuditLogService.list(me,
                req.getParameter("keyword"), req.getParameter("page"), req.getParameter("size"));
        Json.ok(resp, "查询成功", data);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }
}
