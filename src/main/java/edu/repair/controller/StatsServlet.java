package edu.repair.controller;

import edu.repair.dto.SessionUser;
import edu.repair.dto.StatsOverview;
import edu.repair.service.StatsService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /api/stats/overview — 看板（管理员全局 / 学生本人 / 维修工本人）。 */
@WebServlet("/api/stats/overview")
public class StatsServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = requireLogin(req);
        StatsOverview overview = StatsService.overview(me);
        Json.ok(resp, "查询成功", overview.toJson());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }
}
