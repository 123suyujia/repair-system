package edu.repair.controller;

import edu.repair.util.Db;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.OffsetDateTime;

/** 健康检查：GET /repair-system/api/health。 */
@WebServlet("/api/health")
public class HealthServlet extends HttpServlet {
    private static final String VERSION = "0.6.0";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        boolean dbUp = Db.ping();
        String data = "{\"status\":\"UP\",\"version\":" + Json.quote(VERSION)
                + ",\"database\":" + Json.quote(dbUp ? "UP" : "DOWN")
                + ",\"dbConfigured\":" + Db.configured()
                + ",\"dbError\":" + Json.quote(Db.lastError())
                + ",\"time\":" + Json.quote(OffsetDateTime.now().toString()) + "}";
        Json.send(resp, 200, "SUCCESS", "服务正常", data);
    }
}
