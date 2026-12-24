package edu.repair.util;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

/**
 * 极简 JSON 工具：字符串转义 + 统一响应格式 {code, message, data}。
 * 不引第三方 JSON 库（保持与课堂统一环境一致）。
 */
public final class Json {
    private Json() {}

    /** 把字符串转成带引号的 JSON 字符串字面量；null → null 字面量。 */
    public static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20 || Character.isSurrogate(c)) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /** 把常见 Java 值转成 JSON 片段（String/Number/Boolean/null/Map/Iterable）。 */
    public static String value(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof String s) {
            return quote(s);
        }
        if (v instanceof Number || v instanceof Boolean) {
            return v.toString();
        }
        if (v instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(quote(String.valueOf(e.getKey()))).append(':').append(value(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if (v instanceof Iterable<?> it) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object o : it) {
                if (!first) sb.append(',');
                first = false;
                sb.append(value(o));
            }
            return sb.append(']').toString();
        }
        return quote(v.toString());
    }

    /** 按统一格式写出响应。dataJson 必须是合法 JSON 片段（可为 null）。 */
    public static void send(HttpServletResponse resp, int status, String code, String message, String dataJson)
            throws IOException {
        resp.setStatus(status);
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        resp.getWriter().write("{\"code\":" + quote(code)
                + ",\"message\":" + quote(message)
                + ",\"data\":" + (dataJson == null ? "null" : dataJson) + "}");
    }

    public static void ok(HttpServletResponse resp, String message, String dataJson) throws IOException {
        send(resp, 200, "SUCCESS", message, dataJson);
    }

    public static void ok(HttpServletResponse resp, String dataJson) throws IOException {
        ok(resp, "操作成功", dataJson);
    }

    public static void error(HttpServletResponse resp, int status, String code, String message) throws IOException {
        send(resp, status, code, message, null);
    }
}
