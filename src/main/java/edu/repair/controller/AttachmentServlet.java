package edu.repair.controller;

import edu.repair.dto.SessionUser;
import edu.repair.exception.ApiException;
import edu.repair.service.AttachmentService;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** GET /api/attachments/{id} — 带权限检查的图片下载（inline 显示）。 */
@WebServlet("/api/attachments/*")
public class AttachmentServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) throw ApiException.notFound("附件不存在");

        String s = path.startsWith("/") ? path.substring(1) : path;
        long id;
        try {
            id = Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw ApiException.notFound("附件不存在");
        }

        AttachmentService.Download d = AttachmentService.load(me, id);
        String ct = d.attachment().contentType();
        resp.setContentType(ct == null ? "application/octet-stream" : ct);
        resp.setContentLengthLong(d.bytes().length);
        resp.setHeader("Cache-Control", "private, max-age=60");
        String enc = URLEncoder.encode(d.attachment().originalName(), StandardCharsets.UTF_8).replace("+", "%20");
        resp.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + enc);
        resp.getOutputStream().write(d.bytes());
    }
}
