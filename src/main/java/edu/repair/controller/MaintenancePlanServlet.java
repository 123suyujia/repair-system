package edu.repair.controller;

import edu.repair.dto.MaintenancePlanPage;
import edu.repair.dto.MaintenancePlanView;
import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.service.MaintenancePlanService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 预防性维护（仅 ADMIN）：
 *   GET  /api/maintenance-plans?filter=all|overdue|soon|due&page=&size=
 *   GET  /api/maintenance-plans/summary         → {overdue, dueSoon, total}
 *   POST /api/maintenance-plans                 新增 {assetId,title,cycleDays}
 *   POST /api/maintenance-plans/{id}/done       标记完成 → 自动算下次到期
 */
@WebServlet("/api/maintenance-plans/*")
public class MaintenancePlanServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireRole(req, Role.ADMIN);
        String path = req.getPathInfo();
        if ("/summary".equals(path)) {
            Json.ok(resp, "查询成功", MaintenancePlanService.summary());
            return;
        }
        if (path != null && !"/".equals(path)) throw ApiException.notFound("接口不存在");
        MaintenancePlanPage page = MaintenancePlanService.list(
                req.getParameter("filter"), req.getParameter("page"), req.getParameter("size"));
        Json.ok(resp, "查询成功", page.toJson());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireRole(req, Role.ADMIN);
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) {
            MaintenancePlanView created = MaintenancePlanService.create(
                    req.getParameter("assetId"), req.getParameter("title"), req.getParameter("cycleDays"));
            resp.setHeader("Location", req.getContextPath() + "/api/maintenance-plans/" + created.id());
            Json.send(resp, 201, "SUCCESS", "保养计划已创建", created.toJson());
            return;
        }
        if (path.endsWith("/done")) {
            long id = parseDoneId(path);
            Json.ok(resp, "已标记完成", MaintenancePlanService.markDone(id).toJson());
            return;
        }
        throw ApiException.notFound("接口不存在");
    }

    private static long parseDoneId(String path) {
        String s = path.startsWith("/") ? path.substring(1) : path;
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        String[] parts = s.split("/");
        if (parts.length != 2 || !"done".equals(parts[1])) throw ApiException.notFound("接口不存在");
        try {
            long id = Long.parseLong(parts[0]);
            if (id > 0) return id;
        } catch (NumberFormatException ignore) { }
        throw ApiException.notFound("保养计划不存在");
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET, POST");
    }
}
