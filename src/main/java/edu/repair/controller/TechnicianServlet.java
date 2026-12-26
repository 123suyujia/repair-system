package edu.repair.controller;

import edu.repair.dto.TechnicianLoadView;
import edu.repair.model.Role;
import edu.repair.service.UserService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/** GET /api/users/technicians — 仅管理员：维修工列表 + 在办单数（派单负载）。 */
@WebServlet("/api/users/technicians")
public class TechnicianServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireRole(req, Role.ADMIN);
        List<TechnicianLoadView> list = UserService.technicianLoads();
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i).toJson());
        }
        sb.append(']');
        Json.ok(resp, "查询成功", sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }
}
