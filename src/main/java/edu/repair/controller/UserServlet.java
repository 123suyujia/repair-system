package edu.repair.controller;

import edu.repair.dto.UserView;
import edu.repair.model.Role;
import edu.repair.service.UserService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/** GET /api/users[?role=STUDENT|TECHNICIAN|ADMIN] — 仅管理员。 */
@WebServlet("/api/users")
public class UserServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireRole(req, Role.ADMIN);
        List<UserView> users = UserService.list(req.getParameter("role"));

        StringBuilder data = new StringBuilder("[");
        for (int i = 0; i < users.size(); i++) {
            if (i > 0) data.append(',');
            data.append(users.get(i).toJson());
        }
        data.append(']');

        Json.ok(resp, "查询成功", data.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        methodNotAllowed(resp, "GET");
    }
}
