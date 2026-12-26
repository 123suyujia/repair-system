package edu.repair.dto;

import edu.repair.model.User;
import edu.repair.util.Json;

/** 管理员查看用户列表用的视图：不含 password_hash。 */
public record UserView(long id, String username, String displayName, String role, String phone, boolean enabled, String building) {

    public static UserView from(User u) {
        return new UserView(u.id(), u.username(), u.displayName(), u.role().name(), u.phone(), u.enabled(), u.building());
    }

    public String toJson() {
        return "{\"id\":" + id
                + ",\"username\":" + Json.quote(username)
                + ",\"displayName\":" + Json.quote(displayName)
                + ",\"role\":" + Json.quote(role)
                + ",\"phone\":" + Json.quote(phone)
                + ",\"enabled\":" + enabled
                + ",\"building\":" + Json.quote(building) + "}";
    }
}
