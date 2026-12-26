package edu.repair.controller;

import edu.repair.dto.AssetPage;
import edu.repair.dto.AssetView;
import edu.repair.dto.SessionUser;
import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.service.AssetService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 资产台账：
 *   GET  /api/assets[?keyword=&building=&categoryId=&status=&page=&size=]   列表（宿管强制本楼栋）
 *   GET  /api/assets/{id}                                                  详情 + 历史工单
 *   POST /api/assets                                                       新增（ADMIN）
 *   POST /api/assets/{id}                                                  修改（ADMIN；code 不可改）
 */
@WebServlet("/api/assets/*")
public class AssetServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) {
            AssetPage page = AssetService.list(me,
                    req.getParameter("keyword"), req.getParameter("building"),
                    req.getParameter("categoryId"), req.getParameter("status"),
                    req.getParameter("page"), req.getParameter("size"));
            Json.ok(resp, "查询成功", page.toJson());
            return;
        }
        Json.ok(resp, "查询成功", AssetService.detail(me, parseId(path)).toJson());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireRole(req, Role.ADMIN);
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) {
            AssetView created = AssetService.create(
                    req.getParameter("code"), req.getParameter("name"), req.getParameter("categoryId"),
                    req.getParameter("building"), req.getParameter("location"),
                    req.getParameter("note"), req.getParameter("status"));
            resp.setHeader("Location", req.getContextPath() + "/api/assets/" + created.id());
            Json.send(resp, 201, "SUCCESS", "资产已创建", created.toJson());
            return;
        }
        long id = parseId(path);
        AssetView updated = AssetService.update(id,
                req.getParameter("name"), req.getParameter("categoryId"), req.getParameter("building"),
                req.getParameter("location"), req.getParameter("note"), req.getParameter("status"));
        Json.ok(resp, "资产已更新", updated.toJson());
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET, POST");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET, POST");
    }

    private static long parseId(String path) {
        String s = path.startsWith("/") ? path.substring(1) : path;
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        try {
            long id = Long.parseLong(s);
            if (id > 0) return id;
        } catch (NumberFormatException ignore) {
            // fallthrough
        }
        throw ApiException.notFound("资产不存在");
    }
}
