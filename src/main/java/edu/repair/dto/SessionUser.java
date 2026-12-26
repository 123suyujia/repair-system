package edu.repair.dto;

import edu.repair.model.Role;
import edu.repair.model.User;
import edu.repair.util.Json;

/**
 * 放进 HttpSession 的当前登录用户，也是 /api/sessions/* 的响应形状。
 * 不含 passwordHash。
 */
public record SessionUser(long id, String username, String displayName, Role role, String building) {
    public static final String SESSION_KEY = "sessionUser";

    public static SessionUser from(User user) {
        return new SessionUser(user.id(), user.username(), user.displayName(), user.role(), user.building());
    }

    public String toJson() {
        return "{\"id\":" + id
                + ",\"username\":" + Json.quote(username)
                + ",\"displayName\":" + Json.quote(displayName)
                + ",\"role\":" + Json.quote(role.name())
                + ",\"building\":" + Json.quote(building) + "}";
    }
}
