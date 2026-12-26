(function () {
    'use strict';

    var ROLE_TEXT = { STUDENT: '学生', TECHNICIAN: '维修工', ADMIN: '管理员' };
    var STATUS_TEXT = {
        PENDING: '待派单', ASSIGNED: '已派单', IN_PROGRESS: '处理中',
        COMPLETED: '待验收', CLOSED: '已关闭', CANCELLED: '已取消'
    };
    var PRIORITY_TEXT = { LOW: '低', NORMAL: '普通', HIGH: '高', URGENT: '紧急' };

    window.roleText = function (r) { return ROLE_TEXT[r] || r; };
    window.statusText = function (s) { return STATUS_TEXT[s] || s; };
    window.priorityText = function (p) { return PRIORITY_TEXT[p] || p; };

    /** 顶部栏：拉当前用户 → 填 #who / #roleBadge / 绑定 #logoutButton / 通知铃铛。返回 me。 */
    window.initHeader = async function () {
        var me = await api.get('sessions/current');
        var who = document.getElementById('who');
        if (who) who.textContent = me.displayName + '（' + me.username + '）';
        var badge = document.getElementById('roleBadge');
        if (badge) badge.textContent = roleText(me.role);
        var btn = document.getElementById('logoutButton');
        if (btn) {
            btn.addEventListener('click', async function () {
                try { await api.del('sessions/current'); } catch (e) { /* ignore */ }
                window.location.href = 'index.html';
            });
        }
        await addBell();
        return me;
    };

    async function addBell() {
        if (document.getElementById('bellLink')) return;
        var box = document.querySelector('.userbox');
        if (!box) return;

        var a = document.createElement('a');
        a.id = 'bellLink';
        a.className = 'bell';
        a.href = 'notifications.html';
        a.title = '通知中心';
        a.appendChild(document.createTextNode('🔔'));
        var badge = document.createElement('span');
        badge.id = 'bellBadge';
        badge.className = 'bell-badge';
        badge.hidden = true;
        a.appendChild(badge);
        box.insertBefore(a, box.firstChild);

        try {
            var c = await api.get('notifications/unread-count');
            if (c && c.count > 0) {
                badge.textContent = c.count > 99 ? '99+' : String(c.count);
                badge.hidden = false;
            }
        } catch (e) { /* 未读拉取失败不影响页面 */ }
    }

    /** 小工具：创建带 textContent 的元素（避免 innerHTML 注入）。 */
    window.el = function (tag, className, text) {
        var e = document.createElement(tag);
        if (className) e.className = className;
        if (text !== undefined && text !== null) e.textContent = text;
        return e;
    };
})();
