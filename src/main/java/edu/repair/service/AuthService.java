package edu.repair.service;

import edu.repair.dao.UserDao;
import edu.repair.exception.ApiException;
import edu.repair.model.User;
import edu.repair.util.Db;
import edu.repair.util.Password;

/** 登录用例：查用户 → 校验密码 → 检查启用状态。 */
public final class AuthService {
    /** 用户名不存在时也要做一次同样代价的散列校验，避免通过响应时间探测用户名是否存在。 */
    private static final String DUMMY_HASH = Password.hash("timing-equalizer-not-a-real-password");

    private AuthService() {}

    public static User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw ApiException.badRequest("用户名和密码不能为空");
        }
        if (username.length() > 64 || password.length() > 128) {
            throw ApiException.badRequest("用户名或密码过长");
        }

        User user = Db.inConnection(c -> UserDao.findByUsername(c, username));
        if (user == null) {
            Password.verify(password, DUMMY_HASH);
            throw new ApiException(401, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!Password.verify(password, user.passwordHash())) {
            throw new ApiException(401, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!user.enabled()) {
            throw new ApiException(403, "ACCOUNT_DISABLED", "账号已停用");
        }
        return user;
    }
}
