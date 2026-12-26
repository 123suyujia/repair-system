package edu.repair.service;

import edu.repair.dao.UserDao;
import edu.repair.dto.TechnicianLoadView;
import edu.repair.dto.UserView;
import edu.repair.exception.ApiException;
import edu.repair.model.Role;
import edu.repair.model.User;
import edu.repair.util.Db;

import java.util.ArrayList;
import java.util.List;

/** 用户查询（管理员）。 */
public final class UserService {
    private UserService() {}

    public static List<UserView> list(String roleFilter) {
        Role role = null;
        if (roleFilter != null && !roleFilter.isBlank()) {
            try {
                role = Role.valueOf(roleFilter);
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("role 取值非法");
            }
        }
        final Role r = role;
        List<User> users = Db.inConnection(c ->
                r == null ? UserDao.findAll(c) : UserDao.findByRole(c, r));

        List<UserView> views = new ArrayList<>();
        for (User u : users) {
            views.add(UserView.from(u));
        }
        return views;
    }

    /** 管理员派单时用：维修工 + 在办负载。 */
    public static List<TechnicianLoadView> technicianLoads() {
        return Db.inConnection(UserDao::findTechnicianLoads);
    }
}
