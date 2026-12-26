package edu.repair.controller;

import edu.repair.service.BuildingService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /api/buildings — 楼栋 / 区域列表（登录可见；新建报修的下拉用）。 */
@WebServlet("/api/buildings")
public class BuildingServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireLogin(req);
        Json.ok(resp, "查询成功", Json.value(BuildingService.list()));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }
}
