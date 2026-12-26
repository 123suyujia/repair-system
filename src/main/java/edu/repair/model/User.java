package edu.repair.model;

import java.time.LocalDateTime;

/** 用户（数据库 app_user 的一行）。passwordHash 只在服务端使用，绝不出现在 API 响应里。 */
public record User(long id,
                   String username,
                   String passwordHash,
                   String displayName,
                   Role role,
                   String phone,
                   String building,
                   boolean enabled,
                   LocalDateTime createdAt) {
}
