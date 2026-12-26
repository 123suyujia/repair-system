package edu.repair.service;

import edu.repair.dao.NotificationDao;
import edu.repair.dto.NotificationPage;
import edu.repair.dto.NotificationView;
import edu.repair.dto.SessionUser;
import edu.repair.exception.ApiException;
import edu.repair.util.Db;

import java.util.List;

/** 站内通知：我的通知列表、未读数、标记已读（都只能操作自己的通知）。 */
public final class NotificationService {
    private NotificationService() {}

    public static NotificationPage page(SessionUser user, String unreadParam, String pageParam, String sizeParam) {
        boolean unreadOnly = parseBoolean(unreadParam, "unread");
        int page = parsePositiveInt(pageParam, 1, "page");
        int size = parsePositiveInt(sizeParam, 20, "size");
        if (size > 50) size = 50;
        final int safeSize = size;
        final int offset = (page - 1) * safeSize;
        final int limit = safeSize;
        final boolean uo = unreadOnly;

        return Db.inConnection(c -> {
            long unread = NotificationDao.countUnread(c, user.id());
            long total = NotificationDao.count(c, user.id(), uo);
            List<NotificationView> items = NotificationDao.findPage(c, user.id(), uo, offset, limit);
            return new NotificationPage(items, page, safeSize, total, unread);
        });
    }

    public static long unreadCount(SessionUser user) {
        return Db.inConnection(c -> NotificationDao.countUnread(c, user.id()));
    }

    public static void markRead(SessionUser user, long id) {
        int n = Db.inTransaction(c -> NotificationDao.markRead(c, id, user.id()));
        if (n == 0) {
            throw ApiException.notFound("通知不存在");
        }
    }

    public static int markAllRead(SessionUser user) {
        return Db.inTransaction(c -> NotificationDao.markAllRead(c, user.id()));
    }

    private static boolean parseBoolean(String value, String name) {
        if (value == null || value.isBlank()) return false;
        String v = value.trim().toLowerCase();
        if (v.equals("true") || v.equals("1")) return true;
        if (v.equals("false") || v.equals("0")) return false;
        throw ApiException.badRequest(name + " 取值非法（true/false）");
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
