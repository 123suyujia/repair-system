package edu.repair.controller;

import edu.repair.model.Category;
import edu.repair.service.CategoryService;
import edu.repair.util.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/** GET /api/categories — 登录后可见的报修分类。 */
@WebServlet("/api/categories")
public class CategoryServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        requireLogin(req);
        List<Category> list = CategoryService.list();
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            Category c = list.get(i);
            sb.append("{\"id\":").append(c.id())
              .append(",\"name\":").append(Json.quote(c.name()))
              .append(",\"sort\":").append(c.sort())
              .append('}');
        }
        sb.append(']');
        Json.ok(resp, "查询成功", sb.toString());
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
