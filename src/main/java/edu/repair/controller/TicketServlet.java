package edu.repair.controller;

import edu.repair.dto.PageResult;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketDetailView;
import edu.repair.dto.TicketView;
import edu.repair.dto.TransitionRequest;
import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.service.TicketService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 报修单（D3 部分）：
 *   GET  /api/tickets                列表（按角色过滤；?status=&categoryId=&keyword=&page=&size=）
 *   POST /api/tickets                提交报修（仅 STUDENT）→ 201 + Location
 *   GET  /api/tickets/{id}           详情（含 events 时间线）
 */
@WebServlet("/api/tickets/*")
public class TicketServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo();

        if (path == null || "/".equals(path)) {
            PageResult page = TicketService.list(me,
                    req.getParameter("status"),
                    req.getParameter("categoryId"),
                    req.getParameter("keyword"),
                    req.getParameter("page"),
                    req.getParameter("size"),
                    req.getParameter("overdue"));
            Json.ok(resp, "查询成功", page.toJson());
            return;
        }

        long id = parseId(path);
        TicketDetailView detail = TicketService.detail(me, id);
        Json.ok(resp, "查询成功", detail.toJson());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo();
        if (path != null && !"/".equals(path)) {
            // POST /api/tickets/{id}/transitions
            long ticketId = parseTransitionTicketId(path);
            SessionUser actor = requireLogin(req);
            TransitionRequest request = TransitionRequest.parse(
                    req.getParameter("action"),
                    req.getParameter("note"),
                    req.getParameter("assigneeId"),
                    req.getParameter("rating"),
                    req.getParameter("ratingComment"));
            TicketDetailView detail = TicketService.transition(actor, ticketId, request);
            Json.ok(resp, "操作成功", detail.toJson());
            return;
        }
        SessionUser me = requireRole(req, Role.STUDENT);
        TicketView created = TicketService.create(me,
                req.getParameter("title"),
                req.getParameter("description"),
                req.getParameter("categoryId"),
                req.getParameter("location"),
                req.getParameter("priority"));
        resp.setHeader("Location", req.getContextPath() + "/api/tickets/" + created.id());
        Json.send(resp, 201, "SUCCESS", "报修提交成功", created.toJson());
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET, POST");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET, POST");
    }

    /** /{id}/transitions → 返回 id；其它 path 一律 404。 */
    private static long parseTransitionTicketId(String path) {
        String s = path;
        if (s.startsWith("/")) s = s.substring(1);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        String[] parts = s.split("/");
        if (parts.length != 2 || !"transitions".equals(parts[1])) {
            throw ApiException.notFound("接口不存在");
        }
        return parseId("/" + parts[0]);
    }

    private static long parseId(String pathInfo) {
        String s = pathInfo;
        if (s.startsWith("/")) s = s.substring(1);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (s.isEmpty() || s.contains("/")) {
            throw ApiException.notFound("工单不存在");
        }
        try {
            long id = Long.parseLong(s);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw ApiException.notFound("工单不存在");
        }
    }
}
