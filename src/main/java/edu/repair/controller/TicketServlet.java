package edu.repair.controller;

import edu.repair.dto.AttachmentView;
import edu.repair.dto.PageResult;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketDetailView;
import edu.repair.dto.TicketView;
import edu.repair.dto.TransitionRequest;
import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.service.AttachmentService;
import edu.repair.service.TicketService;
import edu.repair.util.Json;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 报修单（D3 部分）：
 *   GET  /api/tickets                列表（按角色过滤；?status=&categoryId=&keyword=&page=&size=）
 *   POST /api/tickets                提交报修（仅 STUDENT）→ 201 + Location
 *   GET  /api/tickets/{id}           详情（含 events 时间线）
 */
@WebServlet("/api/tickets/*")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024,
        fileSizeThreshold = 1024 * 1024)
public class TicketServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo();

        if ("/export".equals(path)) {
            if (me.role() != Role.ADMIN) {
                throw ApiException.forbidden("只有管理员可以导出");
            }
            String csv = TicketService.exportCsv(me, req.getParameter("status"),
                    req.getParameter("categoryId"), req.getParameter("keyword"), req.getParameter("overdue"));
            resp.setContentType("text/csv; charset=UTF-8");
            resp.setCharacterEncoding("UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"tickets.csv\"");
            resp.getWriter().write("\uFEFF" + csv);
            return;
        }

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
        if (path != null && path.endsWith("/urge")) {
            long ticketId = parseUrgeTicketId(path);
            SessionUser actor = requireLogin(req);
            TicketDetailView detail = TicketService.urge(actor, ticketId, req.getParameter("note"));
            Json.ok(resp, "已催办", detail.toJson());
            return;
        }
        if (path != null && path.endsWith("/attachments")) {
            SessionUser actor = requireLogin(req);
            long ticketId = parseAttachmentTicketId(path);
            uploadAttachment(req, resp, actor, ticketId);
            return;
        }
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
                req.getParameter("building"),
                req.getParameter("assetId"),
                req.getParameter("preferredAt"),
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

    /** POST /api/tickets/{id}/attachments（multipart/form-data：file + kind=BEFORE|AFTER）。 */
    private void uploadAttachment(HttpServletRequest req, HttpServletResponse resp,
                                 SessionUser actor, long ticketId) throws IOException {
        String ct = req.getContentType();
        if (ct == null || !ct.toLowerCase().startsWith("multipart/form-data")) {
            throw ApiException.badRequest("请使用 multipart/form-data 上传（字段 file、kind）");
        }
        Part filePart;
        try {
            filePart = req.getPart("file");
        } catch (IllegalStateException e) {
            throw ApiException.badRequest("图片不能超过 5MB");
        } catch (ServletException e) {
            throw new IOException(e);
        }
        if (filePart == null || filePart.getSize() == 0) {
            throw ApiException.badRequest("请选择图片文件（file）");
        }
        if (filePart.getSize() > AttachmentService.MAX_BYTES) {
            throw ApiException.badRequest("图片不能超过 5MB");
        }

        String kind = readPartText(req, "kind");
        String note = readPartText(req, "note");
        String originalName = filePart.getSubmittedFileName();
        String contentType = filePart.getContentType();
        byte[] bytes = filePart.getInputStream().readAllBytes();

        AttachmentView view = AttachmentService.upload(actor, ticketId, kind, originalName,
                contentType, filePart.getSize(), bytes, note);
        resp.setHeader("Location", req.getContextPath() + "/api/attachments/" + view.id());
        Json.send(resp, 201, "SUCCESS", "上传成功", view.toJson());
    }

    private static String readPartText(HttpServletRequest req, String name) throws IOException {
        try {
            Part p = req.getPart(name);
            if (p == null) return null;
            return new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (ServletException e) {
            throw new IOException(e);
        }
    }

    /** /{id}/attachments → 返回 id */
    private static long parseAttachmentTicketId(String path) {
        String s = path;
        if (s.startsWith("/")) s = s.substring(1);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        String[] parts = s.split("/");
        if (parts.length != 2 || !"attachments".equals(parts[1])) {
            throw ApiException.notFound("接口不存在");
        }
        return parseId("/" + parts[0]);
    }

    /** /{id}/urge → 返回 id */
    private static long parseUrgeTicketId(String path) {
        String s = path.startsWith("/") ? path.substring(1) : path;
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        String[] parts = s.split("/");
        if (parts.length != 2 || !"urge".equals(parts[1])) {
            throw ApiException.notFound("接口不存在");
        }
        return parseId("/" + parts[0]);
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
