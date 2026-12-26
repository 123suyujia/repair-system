package edu.repair.service;

import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.dto.SessionUser;
import edu.repair.util.Json;
import edu.repair.util.OperationLog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 管理员查操作日志（读 repair-operations.log，新的在前，keyword 过滤，分页）。 */
public final class AuditLogService {
    private AuditLogService() {}

    public static String list(SessionUser user, String keyword, String pageParam, String sizeParam) {
        if (user.role() != Role.ADMIN) throw ApiException.forbidden("只有管理员可以查看操作日志");

        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 50, "size");
        if (size > 200) size = 200;
        final int safeSize = size;

        List<String> lines = OperationLog.readLines();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<String> filtered = new ArrayList<>();
        for (String line : lines) {
            if (!line.isBlank() && (kw.isEmpty() || line.toLowerCase(Locale.ROOT).contains(kw))) {
                filtered.add(line);
            }
        }
        int total = filtered.size();
        int totalPages = safeSize <= 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
        int from = Math.min((page - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);

        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = to - 1; i >= from; i--) {   // 新的在前
            items.add(parseLine(filtered.get(i)));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("page", page);
        out.put("size", safeSize);
        out.put("total", total);
        out.put("totalPages", totalPages);
        return Json.value(out);
    }

    /** 一行 = 时间 | IP | 方法 | URI | 状态码 | 耗时ms | 用户 | UA */
    private static Map<String, Object> parseLine(String line) {
        String[] f = line.split(" \\| ", -1);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("time", f.length > 0 ? f[0] : "");
        m.put("ip", f.length > 1 ? f[1] : "");
        m.put("method", f.length > 2 ? f[2] : "");
        m.put("uri", f.length > 3 ? f[3] : "");
        m.put("status", f.length > 4 ? parseNum(f[4]) : null);
        m.put("ms", f.length > 5 ? parseNum(f[5].replace("ms", "").trim()) : null);
        m.put("user", f.length > 6 ? f[6] : "");
        m.put("ua", f.length > 7 ? f[7] : "");
        return m;
    }

    private static Integer parseNum(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static int parsePositiveInt(String value, int def, String name) {
        if (value == null || value.isBlank()) return def;
        try {
            int v = Integer.parseInt(value.trim());
            if (v < 1) throw ApiException.badRequest(name + " 必须 >= 1");
            return v;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(name + " 必须是整数");
        }
    }
}
